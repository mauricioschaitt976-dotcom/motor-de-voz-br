package br.voz.motor

import android.content.Context

/** Configurações guardadas só no aparelho. A chave nunca fica escrita no código. */
object Config {
    /** Identificador da voz local Dora (Kokoro pf_dora, sem internet). */
    const val VOZ_DORA = "dora-local"

    val vozes = listOf(
        VOZ_DORA to "Dora, voz local sem internet",
        "pt-BR-FranciscaNeural" to "Francisca, voz online da Azure",
        "pt-BR-AntonioNeural" to "Antônio, voz online da Azure",
    )

    private fun p(c: Context) = c.getSharedPreferences("config", Context.MODE_PRIVATE)

    fun chave(c: Context) = p(c).getString("chave", "").orEmpty()
    fun regiao(c: Context) = p(c).getString("regiao", "brazilsouth").orEmpty()
    fun voz(c: Context) = p(c).getString("voz", VOZ_DORA).orEmpty()

    fun salvar(c: Context, chave: String, regiao: String, voz: String) {
        p(c).edit()
            .putString("chave", chave.trim())
            .putString("regiao", regiao.trim().lowercase())
            .putString("voz", voz)
            .apply()
    }
}
