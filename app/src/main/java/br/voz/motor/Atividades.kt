package br.voz.motor

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.text.InputType
import android.view.View
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import kotlin.concurrent.thread

/** O Android pergunta aqui quais vozes existem. */
class VerificarDados : Activity() {
    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        val r = Intent()
            .putStringArrayListExtra(TextToSpeech.Engine.EXTRA_AVAILABLE_VOICES, arrayListOf("por-BRA"))
            .putStringArrayListExtra(TextToSpeech.Engine.EXTRA_UNAVAILABLE_VOICES, arrayListOf())
        setResult(TextToSpeech.Engine.CHECK_VOICE_DATA_PASS, r)
        finish()
    }
}

/** Frase que as configurações do Android falam no botão "Ouvir exemplo". */
class TextoDeExemplo : Activity() {
    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        setResult(
            TextToSpeech.LANG_AVAILABLE,
            Intent().putExtra("sampleText", "Olá! Este é um teste do Motor de Voz BR."),
        )
        finish()
    }
}

/**
 * Tela de configuração: baixar a Dora, escolher a voz e, se quiser, a Azure.
 * Só campos simples, bons para o TalkBack.
 */
class ConfigActivity : Activity() {
    private var tts: TextToSpeech? = null
    @Volatile private var baixando = false

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        val ctx = this
        val tela = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 48, 48, 48)
        }

        fun rotulo(t: String) = TextView(ctx).apply { text = t; textSize = 18f }
        fun titulo(t: String) = TextView(ctx).apply { text = t; textSize = 22f }

        // ---- Voz local Dora ----
        val statusDora = TextView(ctx).apply {
            textSize = 18f
            accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
        }
        fun atualizarStatusDora() {
            statusDora.text = if (ModeloDora.pronto(ctx)) {
                "A Dora já está baixada neste aparelho e fala sem internet."
            } else {
                "A Dora ainda não foi baixada. O download tem cerca de " +
                    "${ModeloDora.TAMANHO_APROX_MB} megabytes e só precisa ser feito uma vez. " +
                    "Baixe com Wi-Fi, se puder, e só depois escolha o Motor de Voz BR como voz do TalkBack."
            }
        }
        atualizarStatusDora()

        val botaoBaixar = Button(ctx).apply {
            text = "Baixar a voz Dora"
            contentDescription = "Baixar a voz Dora, cerca de ${ModeloDora.TAMANHO_APROX_MB} megabytes"
        }
        botaoBaixar.setOnClickListener {
            if (baixando) return@setOnClickListener
            if (ModeloDora.pronto(ctx)) {
                Toast.makeText(ctx, "A Dora já está baixada", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            baixando = true
            botaoBaixar.isEnabled = false
            var ultimoAnuncio = -1
            thread(name = "baixar-dora") {
                try {
                    ModeloDora.baixar(ctx) { porcentagem ->
                        runOnUiThread {
                            statusDora.text = "Baixando a Dora: $porcentagem por cento."
                            if (porcentagem / 10 != ultimoAnuncio) {
                                ultimoAnuncio = porcentagem / 10
                                statusDora.announceForAccessibility(
                                    "Baixando a Dora: $porcentagem por cento"
                                )
                            }
                        }
                    }
                    runOnUiThread {
                        atualizarStatusDora()
                        statusDora.announceForAccessibility(
                            "Download da Dora concluído. Agora toque em Testar a voz."
                        )
                        Toast.makeText(ctx, "Dora baixada", Toast.LENGTH_LONG).show()
                    }
                } catch (e: Exception) {
                    runOnUiThread {
                        statusDora.text = "O download não deu certo: ${e.message} " +
                            "Sua voz atual do TalkBack não foi alterada."
                        statusDora.announceForAccessibility(statusDora.text)
                    }
                } finally {
                    baixando = false
                    runOnUiThread { botaoBaixar.isEnabled = true }
                }
            }
        }

        // ---- Escolha da voz e Azure ----
        val chave = EditText(ctx).apply {
            hint = "Chave da Azure, só se for usar Francisca ou Antônio"
            contentDescription = "Chave da Azure, opcional"
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
            setText(Config.chave(ctx))
        }
        val regiao = EditText(ctx).apply {
            hint = "Região, por exemplo brazilsouth"
            contentDescription = "Região da Azure"
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
            setText(Config.regiao(ctx))
        }
        val voz = Spinner(ctx).apply {
            contentDescription = "Voz"
            adapter = ArrayAdapter(ctx, android.R.layout.simple_spinner_dropdown_item, Config.vozes.map { it.second })
            setSelection(Config.vozes.indexOfFirst { it.first == Config.voz(ctx) }.coerceAtLeast(0))
        }

        fun salvar() = Config.salvar(ctx, chave.text.toString(), regiao.text.toString(), Config.vozes[voz.selectedItemPosition].first)

        val botaoSalvar = Button(ctx).apply {
            text = "Salvar"
            setOnClickListener { salvar(); Toast.makeText(ctx, "Salvo", Toast.LENGTH_SHORT).show() }
        }
        val botaoTestar = Button(ctx).apply {
            text = "Testar a voz"
            setOnClickListener {
                salvar()
                val escolhida = Config.vozes[voz.selectedItemPosition].first
                if (escolhida == Config.VOZ_DORA && !ModeloDora.pronto(ctx)) {
                    Toast.makeText(ctx, "Baixe a Dora primeiro", Toast.LENGTH_LONG).show()
                    statusDora.announceForAccessibility("Baixe a Dora primeiro, no botão Baixar a voz Dora.")
                    return@setOnClickListener
                }
                tts?.shutdown()
                tts = TextToSpeech(ctx, { status ->
                    if (status == TextToSpeech.SUCCESS) {
                        tts?.speak(
                            "Olá! Eu sou a Dora. Configurações. Botão. Toque duas vezes para ativar.",
                            TextToSpeech.QUEUE_FLUSH, null, "teste",
                        )
                    }
                }, packageName)
            }
        }

        val instrucoes = rotulo(
            "Como usar no TalkBack: primeiro baixe a Dora e teste aqui. Depois, nas " +
                "Configurações do Android, em Acessibilidade, TalkBack, configurações do " +
                "TalkBack, saída de texto para fala, escolha Motor de Voz BR como mecanismo. " +
                "Se não gostar ou se ela demorar, volte ao mesmo lugar e escolha o RHVoice " +
                "de novo. A Letícia continua instalada e nada dela é apagado."
        )

        listOf<View>(
            titulo("Voz local Dora"),
            statusDora,
            botaoBaixar,
            titulo("Voz escolhida"),
            rotulo("Voz"), voz,
            botaoSalvar, botaoTestar,
            titulo("Vozes online da Azure, opcionais"),
            rotulo("Chave da Azure"), chave,
            rotulo("Região"), regiao,
            titulo("Instruções"),
            instrucoes,
        ).forEach { tela.addView(it) }

        setContentView(ScrollView(ctx).apply { addView(tela) })
    }

    override fun onDestroy() {
        tts?.shutdown()
        super.onDestroy()
    }
}
