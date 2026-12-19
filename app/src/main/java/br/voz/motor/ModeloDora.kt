package br.voz.motor

import android.content.Context
import org.apache.commons.compress.archivers.tar.TarArchiveInputStream
import org.apache.commons.compress.compressors.bzip2.BZip2CompressorInputStream
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

/**
 * Modelo local da voz Dora (Kokoro pf_dora).
 *
 * O modelo não vai dentro do APK porque é grande. Ele é baixado uma única
 * vez, na primeira configuração, do pacote oficial kokoro-int8-multi-lang-v1_0
 * do projeto sherpa-onnx no GitHub, conferido pelo SHA-256 conhecido e
 * guardado só no aparelho. Só os arquivos necessários são extraídos.
 * Depois do download, a Dora fala sem internet.
 */
object ModeloDora {
    private const val URL_PACOTE =
        "https://github.com/k2-fsa/sherpa-onnx/releases/download/tts-models/kokoro-int8-multi-lang-v1_0.tar.bz2"
    private const val SHA256_PACOTE =
        "72c347230107ef8a31098ec4d468a605244beef5f1ed00db97efa13518800653"
    private const val PREFIXO = "kokoro-int8-multi-lang-v1_0/"

    /** Tamanho aproximado do download, para avisar antes de baixar. */
    const val TAMANHO_APROX_MB = 127

    fun pasta(c: Context): File = File(c.filesDir, "modelo-dora")

    fun arquivoModelo(c: Context) = File(pasta(c), "model.int8.onnx")
    fun arquivoVozes(c: Context) = File(pasta(c), "voices.bin")
    fun arquivoTokens(c: Context) = File(pasta(c), "tokens.txt")
    fun pastaEspeak(c: Context) = File(pasta(c), "espeak-ng-data")

    /** Verdadeiro só quando todos os arquivos essenciais estão no aparelho. */
    fun pronto(c: Context): Boolean = conferir(pasta(c))

    private fun conferir(pasta: File): Boolean {
        val modelo = File(pasta, "model.int8.onnx")
        val vozes = File(pasta, "voices.bin")
        val tokens = File(pasta, "tokens.txt")
        val espeak = File(pasta, "espeak-ng-data")
        return modelo.isFile && modelo.length() > 50_000_000 &&
            vozes.isFile && vozes.length() > 10_000_000 &&
            tokens.isFile && tokens.length() > 0 &&
            File(espeak, "pt_dict").isFile &&
            File(espeak, "phondata").isFile
    }

    /**
     * Baixa, confere e descompacta o modelo. Deve ser chamado fora da thread
     * principal. [aoProgresso] recebe de 0 a 100.
     */
    fun baixar(c: Context, aoProgresso: (Int) -> Unit) {
        val destino = pasta(c)
        val temporaria = File(c.cacheDir, "modelo-dora-baixando")
        apagarRecursivo(temporaria)
        temporaria.mkdirs()

        val pacote = File(c.cacheDir, "kokoro-int8-multi-lang-v1_0.tar.bz2")
        try {
            baixarArquivo(URL_PACOTE, pacote) { baixados, total ->
                if (total > 0) aoProgresso((baixados * 85 / total).toInt().coerceIn(0, 85))
            }
            aoProgresso(88)
            if (sha256(pacote) != SHA256_PACOTE) {
                throw IOException("O arquivo baixado não passou na conferência. Tente baixar de novo.")
            }
            aoProgresso(90)
            descompactar(pacote, temporaria)
            aoProgresso(97)
            if (!conferir(temporaria)) {
                throw IOException("O modelo baixado veio incompleto. Tente baixar de novo.")
            }
            apagarRecursivo(destino)
            if (!temporaria.renameTo(destino)) {
                copiarRecursivo(temporaria, destino)
                apagarRecursivo(temporaria)
            }
            aoProgresso(100)
        } finally {
            pacote.delete()
            apagarRecursivo(temporaria)
        }
    }

    private fun baixarArquivo(url: String, destino: File, aoProgresso: (Long, Long) -> Unit) {
        val c = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 20_000
            readTimeout = 60_000
            setRequestProperty("User-Agent", "MotorDeVozBR")
        }
        try {
            if (c.responseCode != 200) throw IOException("O servidor respondeu ${c.responseCode}.")
            val total = c.contentLengthLong
            var baixados = 0L
            c.inputStream.use { entrada ->
                destino.outputStream().use { saida ->
                    val buf = ByteArray(64 * 1024)
                    while (true) {
                        val n = entrada.read(buf)
                        if (n < 0) break
                        saida.write(buf, 0, n)
                        baixados += n
                        aoProgresso(baixados, total)
                    }
                }
            }
            if (total > 0 && baixados != total) {
                throw IOException("O download parou no meio. Tente de novo com internet estável.")
            }
        } finally {
            c.disconnect()
        }
    }

    private fun sha256(arquivo: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        arquivo.inputStream().use { entrada ->
            val buf = ByteArray(64 * 1024)
            while (true) {
                val n = entrada.read(buf)
                if (n < 0) break
                digest.update(buf, 0, n)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    /** Extrai só o necessário: modelo, vozes, tokens e espeak-ng em português. */
    private fun descompactar(pacote: File, destino: File) {
        val base = destino.canonicalFile
        TarArchiveInputStream(
            BZip2CompressorInputStream(pacote.inputStream().buffered())
        ).use { entrada ->
            while (true) {
                val item = entrada.nextEntry ?: break
                if (!item.name.startsWith(PREFIXO) || item.isDirectory) continue
                val relativo = item.name.removePrefix(PREFIXO)
                if (!necessario(relativo)) continue
                val alvo = File(base, relativo).canonicalFile
                if (!alvo.path.startsWith(base.path + File.separator)) {
                    throw IOException("Arquivo do modelo com caminho inválido.")
                }
                alvo.parentFile?.mkdirs()
                alvo.outputStream().use { saida -> entrada.copyTo(saida, 64 * 1024) }
            }
        }
    }

    private fun necessario(relativo: String): Boolean {
        if (relativo in setOf("model.int8.onnx", "voices.bin", "tokens.txt", "LICENSE")) {
            return true
        }
        if (!relativo.startsWith("espeak-ng-data/")) return false
        val nome = relativo.removePrefix("espeak-ng-data/")
        return nome.startsWith("phon") ||
            nome == "pt_dict" ||
            nome == "intonations" ||
            nome.startsWith("lang/")
    }

    private fun apagarRecursivo(f: File) {
        if (!f.exists()) return
        if (f.isDirectory) f.listFiles()?.forEach { apagarRecursivo(it) }
        f.delete()
    }

    private fun copiarRecursivo(origem: File, destino: File) {
        if (origem.isDirectory) {
            destino.mkdirs()
            origem.listFiles()?.forEach { copiarRecursivo(it, File(destino, it.name)) }
        } else {
            destino.parentFile?.mkdirs()
            origem.inputStream().use { entrada ->
                destino.outputStream().use { saida -> entrada.copyTo(saida, 64 * 1024) }
            }
        }
    }
}
