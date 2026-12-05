package br.voz.motor

import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/** Voz online da Microsoft Azure (API REST oficial). */
class ProvedorAzure(
    private val chave: String,
    private val regiao: String,
) : ProvedorDeVoz {

    override val taxaAmostragem = 16000

    @Volatile private var conexao: HttpURLConnection? = null

    override fun sintetizar(
        texto: String,
        velocidade: Int,
        tom: Int,
        voz: String,
        aoReceberAudio: (ByteArray, Int) -> Boolean,
    ) {
        val taxa = (velocidade - 100).coerceIn(-50, 200)
        val altura = (tom - 100).coerceIn(-50, 50)
        val ssml = "<speak version='1.0' xml:lang='pt-BR'>" +
            "<voice name='$voz'><prosody rate='${sinal(taxa)}%' pitch='${sinal(altura)}%'>" +
            escapar(texto) +
            "</prosody></voice></speak>"

        val c = (URL("https://$regiao.tts.speech.microsoft.com/cognitiveservices/v1")
            .openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            doOutput = true
            connectTimeout = 10_000
            readTimeout = 15_000
            setRequestProperty("Ocp-Apim-Subscription-Key", chave)
            setRequestProperty("Content-Type", "application/ssml+xml")
            setRequestProperty("X-Microsoft-OutputFormat", "raw-16khz-16bit-mono-pcm")
            setRequestProperty("User-Agent", "MotorDeVozBR")
        }
        conexao = c
        try {
            c.outputStream.use { it.write(ssml.toByteArray(Charsets.UTF_8)) }
            if (c.responseCode != 200) throw IOException("A Azure respondeu ${c.responseCode}")
            c.inputStream.use { entrada ->
                val buf = ByteArray(4096)
                while (true) {
                    val n = entrada.read(buf)
                    if (n < 0) break
                    if (!aoReceberAudio(buf, n)) break
                }
            }
        } finally {
            c.disconnect()
            conexao = null
        }
    }

    override fun cancelar() {
        conexao?.disconnect()
    }

    private fun sinal(v: Int) = if (v >= 0) "+$v" else "$v"

    private fun escapar(t: String) = t
        .replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
        .replace("\"", "&quot;").replace("'", "&apos;")
}
