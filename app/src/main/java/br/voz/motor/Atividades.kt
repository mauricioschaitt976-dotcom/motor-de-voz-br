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

/** Tela de configuração: chave, região e voz. Só campos simples, bons para o TalkBack. */
class ConfigActivity : Activity() {
    private var tts: TextToSpeech? = null

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        val ctx = this
        val tela = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 48, 48, 48)
        }

        fun rotulo(t: String) = TextView(ctx).apply { text = t; textSize = 18f }

        val chave = EditText(ctx).apply {
            hint = "Chave da Azure"
            contentDescription = "Chave da Azure"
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
                tts?.shutdown()
                tts = TextToSpeech(ctx, { status ->
                    if (status == TextToSpeech.SUCCESS) {
                        tts?.speak("Olá! Teste do Motor de Voz BR.", TextToSpeech.QUEUE_FLUSH, null, "teste")
                    }
                }, packageName)
            }
        }

        listOf<View>(
            rotulo("Chave da Azure"), chave,
            rotulo("Região"), regiao,
            rotulo("Voz"), voz,
            botaoSalvar, botaoTestar,
        ).forEach { tela.addView(it) }

        setContentView(ScrollView(ctx).apply { addView(tela) })
    }

    override fun onDestroy() {
        tts?.shutdown()
        super.onDestroy()
    }
}
