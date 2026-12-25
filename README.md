# MeliGuard

Complemento para **MeliUtils** (Forge 1.20.1). Es un mod aparte: se instala **junto** a `meliutils-1.4.1.jar`,
sin tocarlo, en el servidor y en todos los clientes. Hace dos cosas:

1. **Guard anti-inyección**: revisa cada ~30 s (aleatorio) el cliente y avisa al servidor con un latido.
   - Agentes Java (`-javaagent`, `-agentlib`, `-agentpath`, depuradores), el hilo `Attach Listener`,
     palabras bloqueadas en nombres de hilos y en **clases en ejecución**, y cambios en la carpeta `mods`.
   - `requireDisableAttach`: **bloquea** de verdad los injectables `.jar`. Exige que el juego se abra con
     `-XX:+DisableAttachMechanism`; con ese argumento Java rechaza que otro programa se enganche en caliente.
   - Si el cliente deja de enviar el latido, el servidor lo expulsa.
2. **Whitelist de mods por hash**: solo entra quien tenga exactamente tus `.jar`.

## Comandos (`/meliguard whitelist ...`)
`capture <jugador>` · `on` · `off` · `list` · `show <jugador>`

Solo los OP nivel 4 que estén en `admins` (si la lista tiene nombres).

## Configuración (`config/meliguard-common.toml`)
```toml
[general]
	timeoutSeconds = 15

[guard]
	enabled = true
	action = "KICK"            # KICK, BLOCK (no deja volver a entrar hasta reiniciar el juego) o CRASH
	intervalSeconds = 30
	requireDisableAttach = false
	blockedKeywords = ["doomsday"]
	allowedAgents = ["modrinthapp\\meta"]
	ignoredChecks = ["attach"]  # jvm-arg, attach, hilo, pila, mods

[modlist]
	enabled = false
	exemptOps = true
	admins = ["TuNick"]
	allowed = []
```
Los textos siempre llevan comillas; las rutas con `\` usan doble barra `\\`.

## Bloquear injectables .jar (requireDisableAttach)
1. Cada jugador añade `-XX:+DisableAttachMechanism` a los argumentos de Java de su instancia
   (Modrinth App: *Ajustes de la instancia → Java y memoria → Argumentos de Java*).
2. Tú pones `requireDisableAttach = true`. Quien no lo tenga es expulsado y el mensaje le dice qué falta.

**Límites:** no frena a un cheat que entre por una DLL nativa (inyección de proceso), ni a uno que modifique
este mod. Para eso hace falta un anticheat de servidor y revisiones manuales.

## Actualizar los mods del pack
1. `/meliguard whitelist off` y avisar. 2. Actualizar tu carpeta `mods` y repartir el pack.
3. `/meliguard whitelist capture <tu_nick>`. 4. `/meliguard whitelist list` y `/meliguard whitelist on`.

## Compilar
En GitHub: pestaña *Actions* → descarga el JAR de *Artifacts*. En local (JDK 17): `./gradlew build`.
