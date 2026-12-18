#!/data/data/com.termux/files/usr/bin/bash
# Enciende el editor. Solo escucha dentro del celular (127.0.0.1).
if curl -fs -m 3 http://127.0.0.1:8377/healthz >/dev/null 2>&1; then
  echo "El editor ya está encendido. Abre la app Coigüe."
  exit 0
fi
termux-wake-lock 2>/dev/null || true
mkdir -p "$HOME/proyectos"
echo "Encendiendo… deja Termux abierto y vuelve a la app Coigüe."
exec proot-distro login ubuntu --bind "$HOME/proyectos:/root/proyectos" \
  -- bash -lc 'cd /root/proyectos && exec code-server /root/proyectos'
