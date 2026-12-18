#!/bin/bash
# Se ejecuta DENTRO de Ubuntu; lo llama instalar.sh.
set -euo pipefail
export DEBIAN_FRONTEND=noninteractive
apt-get update
apt-get install -y curl ca-certificates git ripgrep build-essential \
  python3 python3-venv python3-pip nodejs npm
command -v code-server >/dev/null || curl -fsSL https://code-server.dev/install.sh | sh

mkdir -p /root/.config/code-server /root/.local/share/code-server/User /root/proyectos
(umask 077; cat > /root/.config/code-server/config.yaml <<CFG
bind-addr: 127.0.0.1:8377
auth: password
password: "$(cat /opt/coigue/clave)"
cert: false
disable-telemetry: true
CFG
)
AJUSTES=/root/.local/share/code-server/User/settings.json
[ -e "$AJUSTES" ] || cat > "$AJUSTES" <<'CFG'
{
  "keyboard.dispatch": "keyCode",
  "files.autoSave": "afterDelay",
  "editor.fontSize": 14,
  "editor.wordWrap": "on",
  "editor.minimap.enabled": false,
  "editor.lineNumbersMinChars": 3,
  "window.menuBarVisibility": "compact",
  "workbench.startupEditor": "none"
}
CFG

FALTARON=""
for e in Anthropic.claude-code ms-python.python batisteo.vscode-django \
         MS-CEINTL.vscode-language-pack-es; do
  code-server --install-extension "$e" || FALTARON="$FALTARON $e"
done
[ -z "$FALTARON" ] || echo "AVISO: no se instalaron:$FALTARON. Búscalas en Extensiones."
