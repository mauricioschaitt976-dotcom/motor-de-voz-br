package br.voz.motor

import android.media.AudioFormat
import android.speech.tts.SynthesisCallback
import android.speech.tts.SynthesisRequest
import android.speech.tts.TextToSpeech
import android.speech.tts.TextToSpeechService
import android.speech.tts.Voice
import java.util.Locale

class ServicoDeVoz : TextToSpeechService() {

    @Volatile private var provedorAtual: ProvedorDeVoz? = null
    @Volatile private var parado = false

    // ---- Idiomas e vozes ----

    private fun idiomaOk(lang: String?) = lang == "por" || lang == "pt"

    override fun onIsLanguageAvailable(lang: String?, country: String?, variant: String?): Int =
        when {
            !idiomaOk(lang) -> TextToSpeech.LANG_NOT_SUPPORTED
            country == "BRA" || country == "BR" -> TextToSpeech.LANG_COUNTRY_AVAILABLE
            else -> TextToSpeech.LANG_AVAILABLE
        }

    override fun onGetLanguage(): Array<String> = arrayOf("por", "BRA", "")

    override fun onLoadLanguage(lang: String?, country: String?, variant: String?): Int =
        onIsLanguageAvailable(lang, country, variant)

    override fun onGetVoices(): List<Voice> = Config.vozes.map { (id, _) ->
        // A Dora roda no aparelho e não precisa de rede; as da Azure, sim.
        val precisaRede = id != Config.VOZ_DORA
        Voice(id, Locale("pt", "BR"), Voice.QUALITY_VERY_HIGH, Voice.LATENCY_NORMAL, precisaRede, emptySet())
    }

    override fun onGetDefaultVoiceNameFor(lang: String?, country: String?, variant: String?): String? =
        if (idiomaOk(lang)) Config.voz(this) else null

    override fun onIsValidVoiceName(name: String?): Int =
        if (Config.vozes.any { it.first == name }) TextToSpeech.SUCCESS else TextToSpeech.ERROR

    override fun onLoadVoice(name: String?): Int = onIsValidVoiceName(name)

    // ---- Fala ----

    override fun onStop() {
        parado = true
        provedorAtual?.cancelar()
    }

    override fun onSynthesizeText(request: SynthesisRequest, callback: SynthesisCallback) {
        parado = false
        val texto = request.charSequenceText?.toString().orEmpty()
        if (texto.isBlank()) { callback.done(); return }

        val vozPedida = request.voiceName?.takeIf { v -> Config.vozes.any { it.first == v } }
            ?: Config.voz(this)
        val chave = Config.chave(this)

        // Escolhe a fonte antes de abrir o canal de áudio. Se a Dora foi a
        // escolhida mas o modelo ainda não foi baixado (ou falhou ao carregar)
        // e existe chave da Azure, fala com a Francisca em vez de ficar mudo.
        var voz = vozPedida
        var provedor: ProvedorDeVoz
        if (vozPedida == Config.VOZ_DORA) {
            val dora = ProvedorKokoro(this)
            provedor = try {
                dora.preparar()
                dora
            } catch (e: Exception) {
                if (chave.isBlank()) { callback.error(); return }
                voz = "pt-BR-FranciscaNeural"
                ProvedorAzure(chave, Config.regiao(this))
            }
        } else {
            if (chave.isBlank()) { callback.error(); return } // falta configurar a chave
            provedor = ProvedorAzure(chave, Config.regiao(this))
        }
        provedorAtual = provedor

        if (callback.start(provedor.taxaAmostragem, AudioFormat.ENCODING_PCM_16BIT, 1) != TextToSpeech.SUCCESS) {
            callback.error(); return
        }
        try {
            for (trecho in dividirEmFrases(texto)) {
                if (parado) break
                provedor.sintetizar(trecho, request.speechRate, request.pitch, voz) { dados, n ->
                    enviar(callback, dados, n)
                }
            }
            if (!parado) callback.done()
        } catch (e: Exception) {
            if (!parado) callback.error()
        } finally {
            provedorAtual = null
        }
    }

    /** Frases curtas começam a falar mais cedo e deixam o "parar" mais rápido. */
    private fun dividirEmFrases(t: String): List<String> =
        t.split(Regex("(?<=[.!?…;:\\n])\\s+")).filter { it.isNotBlank() }

    private fun enviar(cb: SynthesisCallback, dados: ByteArray, n: Int): Boolean {
        var pos = 0
        val max = cb.maxBufferSize
        while (pos < n) {
            if (parado) return false
            val len = minOf(max, n - pos)
            if (cb.audioAvailable(dados, pos, len) != TextToSpeech.SUCCESS) return false
            pos += len
        }
        return true
    }
}
