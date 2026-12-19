package br.voz.motor

import android.content.Context
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.zip.ZipInputStream

/**
 * Modelo local da voz Dora (Kokoro pf_dora).
 *
 * O modelo não vai dentro do APK porque tem mais de 100 MB. Ele é baixado
 * uma única vez, na primeira configuração, da release oficial deste projeto
 * no GitHub, conferido pelo SHA-256 publicado junto e guardado só no aparelho.
 * Depois do download, a Dora fala sem internet.
 */
object ModeloDora {
    const val VERSAO = "v0.2.0"

    private const val URL_ZIP =
        "https://github.com/mauricioschaitt976-dotcom/motor-de-voz-br/releases/download/$VERSAO/modelo-dora.zip"
    private const val URL_SHA256 = "$URL_ZIP.sha256"

    /** Tamanho aproximado do download, para avisar antes de baixar. */
    const val TAMANHO_APROX_MB = 86

    fun pasta(c: Context): File = File(c.filesDir, "modelo-dora")

    fun arquivoModelo(c: Context) = File(pasta(c), "model.int8.onnx")
    fun arquivoVozes(c: Context) = File(pasta(c), "voices.bin")
    fun arquivoTokens(c: Context) = File(pasta(c), "tokens.txt")
    fun pastaEspeak(c: Context) = File(pasta(c), "espeak-ng-data")

    /** Verdadeiro só quando todos os arquivos essenciais estão no aparelho. */
    fun pronto(c: Context): Boolean {
        val modelo = arquivoModelo(c)
        val vozes = arquivoVozes(c)
        val tokens = arquivoTokens(c)
        val espeak = pastaEspeak(c)
        return modelo.isFile && modelo.length() > 50_000_000 &&
            vozes.isFile && vozes.length() > 100_000 &&
            tokens.isFile && tokens.length() > 0 &&
            File(espeak, "pt_dict").isFile &&
            File(espeak, "phondata").isFile
    }

    /**
     * Baixa, confere e descompacta o modelo. Deve ser chamado fora da thread
     * principal. [aoProgresso] recebe de 0 a 100.
     */
    fun baixar(c: Context, aoProgresso: (Int) -> Unit) {
        val shaEsperado = baixarTexto(URL_SHA256).trim().split(Regex("\\s+")).firstOrNull()
            ?.lowercase()
            ?: throw IOException("Não consegui ler a conferência do modelo.")

        val destino = pasta(c)
        val temporaria = File(c.cacheDir, "modelo-dora-baixando")
        apagarRecursivo(temporaria)
        temporaria.mkdirs()

        val zip = File(c.cacheDir, "modelo-dora.zip")
        try {
            baixarArquivo(URL_ZIP, zip) { baixados, total ->
                if (total > 0) aoProgresso((baixados * 90 / total).toInt().coerceIn(0, 90))
            }
            val shaReal = sha256(zip)
            if (shaReal != shaEsperado) {
                throw IOException("O arquivo baixado não passou na conferência. Tente baixar de novo.")
            }
            aoProgresso(92)
            descompactar(zip, temporaria)
            aoProgresso(97)
            if (!conferirExtraido(temporaria)) {
                throw IOException("O modelo baixado veio incompleto. Tente baixar de novo.")
            }
            apagarRecursivo(destino)
            if (!temporaria.renameTo(destino)) {
                copiarRecursivo(temporaria, destino)
                apagarRecursivo(temporaria)
            }
            aoProgresso(100)
        } finally {
            zip.delete()
            apagarRecursivo(temporaria)
        }
    }

    private fun conferirExtraido(pasta: File): Boolean {
        val modelo = File(pasta, "model.int8.onnx")
        val vozes = File(pasta, "voices.bin")
        val tokens = File(pasta, "tokens.txt")
        val espeak = File(pasta, "espeak-ng-data")
        return modelo.isFile && modelo.length() > 50_000_000 &&
            vozes.isFile && vozes.length() > 100_000 &&
            tokens.isFile && tokens.length() > 0 &&
            File(espeak, "pt_dict").isFile &&
            File(espeak, "phondata").isFile
    }

    private fun baixarTexto(url: String): String {
        val c = abrir(url)
        try {
            if (c.responseCode != 200) throw IOException("O servidor respondeu ${c.responseCode}.")
            return c.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        } finally {
            c.disconnect()
        }
    }

    private fun baixarArquivo(url: String, destino: File, aoProgresso: (Long, Long) -> Unit) {
        val c = abrir(url)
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

    private fun abrir(url: String): HttpURLConnection =
        (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 20_000
            readTimeout = 60_000
            setRequestProperty("User-Agent", "MotorDeVozBR")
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

    private fun descompactar(zip: File, destino: File) {
        val base = destino.canonicalFile
        ZipInputStream(zip.inputStream().buffered()).use { entrada ->
            while (true) {
                val item = entrada.nextEntry ?: break
                val alvo = File(base, item.name).canonicalFile
                if (!alvo.path.startsWith(base.path + File.separator) && alvo != base) {
                    throw IOException("Arquivo do modelo com caminho inválido.")
                }
                if (item.isDirectory) {
                    alvo.mkdirs()
                } else {
                    alvo.parentFile?.mkdirs()
                    alvo.outputStream().use { saida -> entrada.copyTo(saida, 64 * 1024) }
                }
                entrada.closeEntry()
            }
        }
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
