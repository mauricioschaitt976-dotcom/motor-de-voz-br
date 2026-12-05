package br.voz.motor

import android.content.Context

/** Configurações guardadas só no aparelho. A chave nunca fica escrita no código. */
object Config {
    val vozes = listOf(
        "pt-BR-FranciscaNeural" to "Francisca",
        "pt-BR-AntonioNeural" to "Antônio",
    )

    private fun p(c: Context) = c.getSharedPreferences("config", Context.MODE_PRIVATE)

    fun chave(c: Context) = p(c).getString("chave", "").orEmpty()
    fun regiao(c: Context) = p(c).getString("regiao", "brazilsouth").orEmpty()
    fun voz(c: Context) = p(c).getString("voz", vozes[0].first).orEmpty()

    fun salvar(c: Context, chave: String, regiao: String, voz: String) {
        p(c).edit()
            .putString("chave", chave.trim())
            .putString("regiao", regiao.trim().lowercase())
            .putString("voz", voz)
            .apply()
    }
}
