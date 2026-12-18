#!/data/data/com.termux/files/usr/bin/bash
# Instala VS Code (code-server) + Claude Code dentro de Ubuntu, en Termux.
# Se puede volver a ejecutar sin perder nada.
set -euo pipefail
AQUI="$(cd "$(dirname "$0")" && pwd)"
DIR="$HOME/.coigue"

[ "$(uname -m)" = "aarch64" ] || { echo "Se necesita un celular de 64 bits (aarch64)."; exit 1; }

echo "== 1/4 Termux"
pkg update -y
pkg install -y proot-distro curl

mkdir -p "$DIR" "$HOME/proyectos" "$HOME/.termux"
chmod 700 "$DIR"
cp "$AQUI/iniciar.sh" "$AQUI/preparar-ubuntu.sh" "$DIR/"
chmod 700 "$DIR"/*.sh
ln -sf "$DIR/iniciar.sh" "$PREFIX/bin/coigue"
if [ ! -s "$DIR/clave" ]; then
  (umask 077; head -c 16 /dev/urandom | od -An -tx1 | tr -d ' \n' > "$DIR/clave")
fi

echo "== 2/4 Ubuntu"
if ! proot-distro login ubuntu -- true >/dev/null 2>&1; then
  proot-distro install ubuntu
fi

echo "== 3/4 VS Code, Python, Node, Git y Claude (es lo que más demora)"
proot-distro login ubuntu --bind "$DIR:/opt/coigue" -- bash /opt/coigue/preparar-ubuntu.sh

echo "== 4/4 Permiso para que la app encienda el editor"
P="$HOME/.termux/termux.properties"
touch "$P"
sed -i '/^[[:space:]]*allow-external-apps[[:space:]]*=/d' "$P"
printf '\nallow-external-apps=true\n' >> "$P"
termux-reload-settings || true

CLAVE="$(cat "$DIR/clave")"
echo
echo "Listo. Tu clave para la app: $CLAVE"
echo "Tus proyectos van en ~/proyectos"
am start -n cl.mon.coigue/.MainActivity --es clave "$CLAVE" >/dev/null 2>&1 || true
