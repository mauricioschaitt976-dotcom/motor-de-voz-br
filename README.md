# Motor de Voz BR

Motor de síntese de voz (TTS) para Android, feito para funcionar com o TalkBack.
Agora usa as vozes online da Microsoft Azure (Francisca e Antônio). A estrutura permite
trocar ou somar outras fontes de voz, implementando a interface `ProvedorDeVoz`.

## Como usar
1. Crie um recurso "Speech" na Azure e copie a chave e a região.
2. Instale o APK, abra o app "Motor de Voz BR", cole a chave e a região e toque em Salvar.
3. Em Configurações do Android > Saída de texto para fala, escolha "Motor de Voz BR".

## Como compilar
- Pelo GitHub: envie esta pasta para um repositório. A aba Actions gera o APK a cada envio.
- Ou abra no Android Studio e rode `assembleDebug`.

## Segurança
A chave é digitada pela pessoa e fica só no aparelho. Nunca coloque chave no código.

## Manutenção
- Uma vez por ano: subir `targetSdk`/`compileSdk` e testar no Android novo.
- Testar sempre com TalkBack ligado.
