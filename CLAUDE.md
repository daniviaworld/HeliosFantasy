# Helios Fantasy DWT — instrucciones para Claude

Contexto completo del proyecto (reglas, modelo de Firestore, servidor, decisiones, pendientes y guía de portado a Android): **docs/contexto-helios.md**. Léelo antes de tocar nada.

## Reglas que no se pueden romper
- Hay mánagers reales jugando con la web (index.html, GitHub Pages). No romper nada.
- Web, app Android y scripts del servidor comparten el formato de Firestore. Solo se pueden AÑADIR campos opcionales; nunca renombrar ni quitar.
- `leagues/{id}/members/{uid}` se escribe con set SIN merge: cualquier cliente debe enviar todos los campos (replicar payload()/applyMember() de index.html, con v:2) y respetar `rev` (no guardar con datos más antiguos que el servidor).
- Jugadores siempre por id `a` (de API-Football; los que entran desde Biwenger, 10.000.000 + id de Biwenger), nunca por índice del catálogo.
- Dinero guardado en millones (2 decimales), mostrado en euros enteros (800.000 €). Confirmación antes de cualquier acción con dinero.
- Si se cambian results-lib / rounds-lib / market-lib / deals-lib hay que redesplegar las Cloud Functions (carpeta aparte, desplegar.bat).
- index.html es un solo archivo: un error de sintaxis lo rompe todo. Probar antes de entregar.

## App Android (android/)
- Objetivo: idéntica a la web en diseño y funciones (los iPhone usan la web, los Android la app).
- Compila con .github/workflows/android.yml (sin Android Studio); misma clave de firma siempre y subir versionCode en cada versión.
- Se autoactualiza desde las releases `app-v{versión}` del repo.
