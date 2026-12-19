#!/usr/bin/env python3
"""Publica a release de teste v0.2.0 com o APK, rodando dentro do GitHub Actions.

Usa o token do próprio job de compilação (variável GITHUB_TOKEN ou a
credencial que o actions/checkout deixa configurada para este repositório).
Se qualquer passo falhar, apenas avisa: o APK continua disponível como
artefato da compilação.
"""

import base64
import json
import os
import re
import subprocess
import sys
import urllib.error
import urllib.request

REPO = "mauricioschaitt976-dotcom/motor-de-voz-br"
TAG = "v0.2.0"
NOME_APK = "motor-de-voz-br-v0.2.0.apk"


def token() -> str:
    t = os.environ.get("GITHUB_TOKEN", "").strip()
    if t:
        return t
    # Credencial que o actions/checkout grava no git local deste job.
    try:
        saida = subprocess.run(
            ["git", "config", "--get-regexp", r"http\..*\.extraheader"],
            capture_output=True, text=True, timeout=10,
        ).stdout
        m = re.search(r"Authorization: Basic (\S+)", saida, re.IGNORECASE)
        if m:
            decodificado = base64.b64decode(m.group(1)).decode()
            return decodificado.split(":", 1)[-1]
    except Exception:
        pass
    return ""


def avisar(mensagem: str) -> None:
    print(mensagem)
    # Aviso visível nas anotações públicas da compilação, para diagnóstico.
    escapada = mensagem.replace("%", "%25").replace("\r", "%0D").replace("\n", "%0A")
    print(f"::notice title=Publicação da release v0.2.0::{escapada}")


def chamar(metodo: str, url: str, tok: str, dados=None, tipo="application/json"):
    corpo = None
    if dados is not None:
        corpo = dados if isinstance(dados, bytes) else json.dumps(dados).encode()
    req = urllib.request.Request(url, data=corpo, method=metodo)
    req.add_header("Authorization", f"Bearer {tok}")
    req.add_header("Accept", "application/vnd.github+json")
    req.add_header("Content-Type", tipo)
    req.add_header("User-Agent", "MotorDeVozBR-CI")
    with urllib.request.urlopen(req, timeout=120) as resp:
        texto = resp.read().decode()
        return json.loads(texto) if texto else {}


def main() -> int:
    apk = sys.argv[1]
    tok = token()
    if not tok:
        avisar("Sem token do CI; release não publicada.")
        return 0
    api = f"https://api.github.com/repos/{REPO}"
    try:
        try:
            release = chamar("GET", f"{api}/releases/tags/{TAG}", tok)
        except urllib.error.HTTPError as e:
            if e.code != 404:
                raise
            release = chamar("POST", f"{api}/releases", tok, {
                "tag_name": TAG,
                "name": "Motor de Voz BR v0.2.0, teste da voz Dora",
                "body": (
                    "Versão de teste com a voz local Dora (Kokoro pf_dora), "
                    "sem internet depois de baixar o modelo no aplicativo. "
                    "APK somente para aparelhos arm64-v8a, assinado com chave "
                    "de depuração."
                ),
            })
        for asset in release.get("assets", []):
            if asset["name"] == NOME_APK:
                chamar("DELETE", f"{api}/releases/assets/{asset['id']}", tok)
        with open(apk, "rb") as f:
            conteudo = f.read()
        upload_url = release["upload_url"].split("{")[0]
        chamar(
            "POST", f"{upload_url}?name={NOME_APK}", tok,
            dados=conteudo, tipo="application/vnd.android.package-archive",
        )
        avisar(f"Release {TAG} publicada com {NOME_APK} ({len(conteudo)} bytes).")
    except urllib.error.HTTPError as e:  # não derruba a compilação
        corpo = e.read().decode(errors="replace")[:500]
        avisar(f"Não consegui publicar a release: HTTP {e.code} em {e.url}: {corpo}")
    except Exception as e:  # não derruba a compilação
        avisar(f"Não consegui publicar a release: {e!r}")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
