package br.voz.motor

/**
 * Qualquer fonte de voz (Azure agora; a Raquel local ou outra no futuro) implementa isto.
 * O serviço do Android não precisa saber de onde o áudio vem.
 */
interface ProvedorDeVoz {
    /** Taxa de amostragem do áudio PCM 16 bits mono que o provedor devolve. */
    val taxaAmostragem: Int

    /**
     * Gera o áudio do [texto] e entrega aos poucos em [aoReceberAudio] (buffer, quantidade de bytes).
     * Se [aoReceberAudio] devolver false, para de gerar.
     * [velocidade] e [tom]: 100 = normal (padrão do Android).
     */
    fun sintetizar(
        texto: String,
        velocidade: Int,
        tom: Int,
        voz: String,
        aoReceberAudio: (ByteArray, Int) -> Boolean,
    )

    /** Chamado de outra thread quando o Android manda parar a fala. */
    fun cancelar()
}
