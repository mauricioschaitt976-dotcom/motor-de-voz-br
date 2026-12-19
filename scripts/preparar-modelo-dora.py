#!/usr/bin/env python3
"""Prepara o pacote modelo-dora.zip baixado pelo aplicativo na primeira execução.

Baixa o pacote oficial kokoro-int8-multi-lang-v1_0 do sherpa-onnx, mantém só
a voz brasileira pf_dora (a Dora), os tokens e os dados do espeak-ng
necessários ao português, e gera o zip com seu SHA-256.

Licenças: Kokoro e pesos Apache-2.0; sherpa-onnx Apache-2.0;
espeak-ng GPL-3.0 ou posterior; ONNX Runtime MIT.
"""

import hashlib
import os
import shutil
import sys
import tarfile
import urllib.request
import zipfile

URL_PACOTE = (
    "https://github.com/k2-fsa/sherpa-onnx/releases/download/"
    "tts-models/kokoro-int8-multi-lang-v1_0.tar.bz2"
)
# Posição da pf_dora dentro do voices.bin oficial (54 vozes).
INDICE_DORA = 42
TOTAL_VOZES = 54


def baixar(url: str, destino: str) -> None:
    print(f"Baixando {url}")
    urllib.request.urlretrieve(url, destino)


def main() -> int:
    trabalho = sys.argv[1] if len(sys.argv) > 1 else "modelo-dora-trabalho"
    saida_zip = sys.argv[2] if len(sys.argv) > 2 else "modelo-dora.zip"
    os.makedirs(trabalho, exist_ok=True)

    tar_path = os.path.join(trabalho, "kokoro-int8-multi-lang-v1_0.tar.bz2")
    if not os.path.exists(tar_path):
        baixar(URL_PACOTE, tar_path)

    extraido = os.path.join(trabalho, "extraido")
    if os.path.exists(extraido):
        shutil.rmtree(extraido)
    os.makedirs(extraido)
    with tarfile.open(tar_path, "r:bz2") as tar:
        tar.extractall(extraido, filter="data")
    base = os.path.join(extraido, "kokoro-int8-multi-lang-v1_0")

    pacote = os.path.join(trabalho, "pacote")
    if os.path.exists(pacote):
        shutil.rmtree(pacote)
    os.makedirs(pacote)

    # Modelo: ajusta os metadados para uma única voz (a Dora).
    import onnx

    modelo = onnx.load(os.path.join(base, "model.int8.onnx"))
    for prop in modelo.metadata_props:
        if prop.key == "n_speakers":
            prop.value = "1"
        elif prop.key == "id2speaker":
            prop.value = "0->pf_dora"
        elif prop.key == "speaker2id":
            prop.value = "pf_dora->0"
        elif prop.key == "speaker_names":
            prop.value = "pf_dora"
    onnx.save(modelo, os.path.join(pacote, "model.int8.onnx"))

    # Vozes: mantém só o bloco da pf_dora.
    with open(os.path.join(base, "voices.bin"), "rb") as f:
        vozes = f.read()
    bloco = len(vozes) // TOTAL_VOZES
    assert len(vozes) == bloco * TOTAL_VOZES, "voices.bin com tamanho inesperado"
    with open(os.path.join(pacote, "voices.bin"), "wb") as f:
        f.write(vozes[INDICE_DORA * bloco : (INDICE_DORA + 1) * bloco])

    shutil.copy(os.path.join(base, "tokens.txt"), pacote)
    shutil.copy(os.path.join(base, "LICENSE"), os.path.join(pacote, "LICENSE-Kokoro.txt"))

    # espeak-ng: só o necessário para fonemizar português brasileiro.
    origem_espeak = os.path.join(base, "espeak-ng-data")
    destino_espeak = os.path.join(pacote, "espeak-ng-data")
    os.makedirs(destino_espeak)
    for nome in os.listdir(origem_espeak):
        if nome.startswith("phon") or nome in ("pt_dict", "intonations"):
            origem = os.path.join(origem_espeak, nome)
            destino = os.path.join(destino_espeak, nome)
            if os.path.isdir(origem):
                shutil.copytree(origem, destino)
            else:
                shutil.copy(origem, destino)
    shutil.copytree(os.path.join(origem_espeak, "lang"), os.path.join(destino_espeak, "lang"))

    with open(os.path.join(pacote, "LEIA-ME.txt"), "w", encoding="utf-8") as f:
        f.write(
            "Voz Dora (pf_dora) do modelo Kokoro-82M, para o Motor de Voz BR.\n"
            "Kokoro e pesos: Apache-2.0. sherpa-onnx: Apache-2.0.\n"
            "espeak-ng: GPL-3.0 ou posterior. ONNX Runtime: MIT.\n"
            "A fala gerada é sintetizada por inteligência artificial.\n"
        )

    if os.path.exists(saida_zip):
        os.remove(saida_zip)
    with zipfile.ZipFile(saida_zip, "w", zipfile.ZIP_DEFLATED, compresslevel=6) as z:
        for raiz, _pastas, arquivos in os.walk(pacote):
            for nome in sorted(arquivos):
                caminho = os.path.join(raiz, nome)
                z.write(caminho, os.path.relpath(caminho, pacote))

    sha = hashlib.sha256()
    with open(saida_zip, "rb") as f:
        for pedaco in iter(lambda: f.read(1024 * 1024), b""):
            sha.update(pedaco)
    with open(saida_zip + ".sha256", "w", encoding="utf-8") as f:
        f.write(f"{sha.hexdigest()}  {os.path.basename(saida_zip)}\n")

    print(f"{saida_zip}: {os.path.getsize(saida_zip)} bytes")
    print(f"sha256: {sha.hexdigest()}")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
