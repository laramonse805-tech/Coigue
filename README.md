# Coigüe

VS Code en el celular. La app muestra code-server (VS Code de código abierto),
que corre en Ubuntu dentro de Termux.

## Instalar, en este orden

1. **Termux desde F-Droid** (no Play Store). Debe estar antes que el APK.
2. **Compilar el APK**: sube esta carpeta a un repo de GitHub, entra a *Actions → APK*,
   descarga `Coigue-apk`, descomprime e instala.
3. **Instalar el editor**: en Termux, dentro de esta carpeta, con Wi-Fi y unos 5 GB libres:

       bash termux/instalar.sh

4. Se abre Coigüe con la clave puesta. Toca **Guardar y abrir** y acepta el permiso.

## Usar Claude

Abre un archivo, toca **Comandos**, escribe `Claude Code` y elige abrirlo. Inicia sesión con
tu cuenta. Claude Code requiere un plan de pago o una cuenta de Anthropic Console (API).

## Uso diario

- Proyectos: `~/proyectos` en Termux. No uses Git dentro de `/sdcard`: falla.
- Django: `python3 -m venv venv && source venv/bin/activate`, luego
  `python manage.py runserver` y abre `http://127.0.0.1:8000` en el navegador.
- Español: **Comandos** → `Display Language`.
- Ver la clave: `cat ~/.coigue/clave`. Encender a mano: `coigue`.
- Apagar: botón *Exit* en la notificación de Termux.

## Si se cierra solo

En HyperOS: ajustes de la app Termux → batería → *Sin restricciones*. Si sigue, en Opciones de
desarrollador activa *Inhabilitar restricciones de procesos secundarios*.

## Diferencias con VS Code de escritorio

- Las extensiones vienen de Open VSX. No están Pylance, Copilot ni Remote-SSH, que son
  exclusivas de Microsoft.
- *Descargar* del explorador no funciona; copia a `/sdcard/Download` desde la terminal.

## Seguridad

- El editor solo escucha en `127.0.0.1` y pide clave.
- `allow-external-apps=true` deja que las apps con el permiso «Ejecutar comandos en Termux»
  usen Termux. Dáselo solo a Coigüe.

## Firma propia (opcional)

Sin esto, cada APK nuevo exige desinstalar el anterior (tus proyectos no se borran).
En Termux, fuera del repo:

    pkg install openjdk-17
    keytool -genkeypair -keystore ~/coigue.keystore -storetype PKCS12 -alias coigue -keyalg RSA -keysize 4096 -validity 10000
    base64 -w0 ~/coigue.keystore

En GitHub → *Settings → Secrets and variables → Actions* crea `KEYSTORE_B64` (ese texto)
y `KEYSTORE_PASS` (la contraseña). Respalda el archivo y no lo subas al repo.
