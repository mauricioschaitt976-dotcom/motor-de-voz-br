package br.voz.motor

import android.content.Context
import com.k2fsa.sherpa.onnx.OfflineTts
import com.k2fsa.sherpa.onnx.OfflineTtsConfig
import com.k2fsa.sherpa.onnx.OfflineTtsKokoroModelConfig
import com.k2fsa.sherpa.onnx.OfflineTtsModelConfig
import java.io.IOException

/**
 * Voz local Dora: modelo Kokoro (pf_dora) rodando no próprio aparelho com
 * sherpa-onnx e fonemização em português brasileiro pelo espeak-ng embutido.
 * Não usa internet nem chave depois que o modelo foi baixado.
 *
 * Licenças: Kokoro e pesos Apache-2.0; sherpa-onnx Apache-2.0;
 * espeak-ng GPL-3.0 ou posterior; ONNX Runtime MIT. Ver README.
 */
class ProvedorKokoro(private val contexto: Context) : ProvedorDeVoz {

    override val taxaAmostragem = 24000

    @Volatile private var cancelado = false

    /**
     * Carrega o motor antes de o Android abrir o canal de áudio, para que uma
     * falha de modelo apareça antes da fala e o serviço possa usar outra voz.
     */
    fun preparar() {
        if (!ModeloDora.pronto(contexto)) {
            throw IOException("O modelo da Dora ainda não foi baixado.")
        }
        MotorKokoro.obter(contexto)
    }

    override fun sintetizar(
        texto: String,
        velocidade: Int,
        tom: Int,
        voz: String,
        aoReceberAudio: (ByteArray, Int) -> Boolean,
    ) {
        cancelado = false
        preparar()
        val motor = MotorKokoro.obter(contexto)
        // O Android manda 100 para velocidade normal. A Dora aceita bem
        // de metade até duas vezes e meia; acima disso a fala embolaria.
        val velocidadeMotor = (velocidade / 100f).coerceIn(0.5f, 2.5f)
        // O tom (pitch) não tem controle direto no Kokoro; fica o tom natural da Dora.
        // Uma fala por vez: o motor nativo não deve gerar duas ao mesmo tempo.
        synchronized(MotorKokoro) {
        motor.generateWithCallback(
            text = normalizar(texto),
            sid = 42, // pf_dora, a Dora, no pacote oficial de vozes do Kokoro
            speed = velocidadeMotor,
        ) { amostras ->
            if (cancelado) {
                0 // 0 = parar de gerar
            } else {
                val pcm = paraPcm16(amostras)
                if (aoReceberAudio(pcm, pcm.size)) 1 else 0 // 1 = continuar
            }
        }
        }
    }

    override fun cancelar() {
        cancelado = true
    }

    /** Ajustes simples para a leitura ficar natural em português. */
    private fun normalizar(texto: String): String = texto
        .replace("%", " por cento")
        .replace("&", " e ")
        .trim()

    private fun paraPcm16(amostras: FloatArray): ByteArray {
        val pcm = ByteArray(amostras.size * 2)
        for (i in amostras.indices) {
            val valor = (amostras[i].coerceIn(-1f, 1f) * 32767f).toInt()
            pcm[2 * i] = valor.toByte()
            pcm[2 * i + 1] = (valor shr 8).toByte()
        }
        return pcm
    }
}

/** Um único motor carregado por processo, reaproveitado entre as falas. */
private object MotorKokoro {
    @Volatile private var motor: OfflineTts? = null

    @Synchronized
    fun obter(c: Context): OfflineTts {
        motor?.let { return it }
        val config = OfflineTtsConfig(
            model = OfflineTtsModelConfig(
                kokoro = OfflineTtsKokoroModelConfig(
                    model = ModeloDora.arquivoModelo(c).absolutePath,
                    voices = ModeloDora.arquivoVozes(c).absolutePath,
                    tokens = ModeloDora.arquivoTokens(c).absolutePath,
                    dataDir = ModeloDora.pastaEspeak(c).absolutePath,
                    lexicon = "",
                    lang = "pt-br",
                ),
                numThreads = 4,
                debug = false,
                provider = "cpu",
            ),
            maxNumSentences = 1,
        )
        val novo = OfflineTts(config = config)
        motor = novo
        return novo
    }
}
