# Motor de Voz BR

Motor de síntese de voz (TTS) para Android, feito para funcionar com o TalkBack.

A voz principal é a **Dora**: a voz brasileira `pf_dora` do modelo aberto
Kokoro-82M, rodando dentro do próprio aparelho com sherpa-onnx e fonemização
em português brasileiro pelo espeak-ng. Depois de baixar o modelo uma vez
(cerca de 86 MB, na tela do aplicativo), ela fala sem internet e sem chave.

As vozes online da Microsoft Azure (Francisca e Antônio) continuam disponíveis
como opção, para quem tiver chave própria. A estrutura permite trocar ou somar
outras fontes de voz, implementando a interface `ProvedorDeVoz`.

## Como usar a Dora

1. Instale o APK da release e abra o app "Motor de Voz BR".
2. Toque em "Baixar a voz Dora" e espere o download terminar.
3. Toque em "Testar a voz" para ouvir a Dora.
4. Só depois, em Configurações do Android > Acessibilidade > TalkBack >
   configurações do TalkBack > saída de texto para fala, escolha
   "Motor de Voz BR" como mecanismo.
5. Para voltar à voz anterior (por exemplo, RHVoice com a Letícia), escolha
   ela de novo no mesmo lugar. Nada da outra voz é apagado.

Se a Dora estiver escolhida mas o modelo ainda não tiver sido baixado e houver
chave da Azure configurada, o aplicativo fala com a Francisca em vez de ficar
mudo.

## Como usar as vozes da Azure (opcional)

1. Crie um recurso "Speech" na Azure e copie a chave e a região.
2. No app, cole a chave e a região, escolha Francisca ou Antônio e toque em Salvar.
3. Escolha "Motor de Voz BR" como mecanismo de texto para fala do Android.

## Como compilar

- Pelo GitHub: a aba Actions compila o APK a cada envio para a branch main,
  prepara o pacote `modelo-dora.zip` com `scripts/preparar-modelo-dora.py` e
  publica a release de teste v0.2.0 com o APK e o modelo.
- As bibliotecas nativas do sherpa-onnx 1.13.8 (arm64-v8a) são baixadas na
  compilação e não ficam guardadas no repositório.
- O APK de teste é assinado com a chave de depuração e só funciona em
  aparelhos arm64-v8a. Para distribuir de verdade, criar assinatura própria
  fixa e incluir outras arquiteturas.

## Segurança

A chave da Azure é digitada pela pessoa e fica só no aparelho. Nunca coloque
chave no código. O modelo da Dora é baixado da release deste projeto e
conferido pelo SHA-256 publicado junto antes de ser usado.

## Licenças

- Kokoro-82M e pesos da voz pf_dora: Apache-2.0.
- sherpa-onnx: Apache-2.0. A API Kotlin em
  `app/src/main/java/com/k2fsa/sherpa/onnx/Tts.kt` veio do projeto sherpa-onnx.
- espeak-ng, embutido nas bibliotecas nativas do sherpa-onnx e nos dados de
  fonemização: GPL-3.0 ou posterior. Por isso, ao distribuir o aplicativo,
  o código-fonte correspondente deve continuar disponível, como neste
  repositório.
- ONNX Runtime: MIT.

A fala da Dora é sintetizada por inteligência artificial.

## Manutenção

- Uma vez por ano: subir `targetSdk`/`compileSdk` e testar no Android novo.
- Testar sempre com TalkBack ligado, comparando velocidade de resposta,
  interrupção da fala e bateria com a voz usada no dia a dia.
