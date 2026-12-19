# Helios Fantasy DWT: resumen técnico y guía de portado a Android

Dec 3, 2026

## Qué es y estado actual

Helios Fantasy DWT es un manager de fútbol de LaLiga tipo Comunio y
Fantasy Marca, hecho por Francisco (DANIVIA World Technologies,
Benidorm) para una liga privada de unos 12 amigos, la \"Liga DWT\".
Funciona de verdad: hay mánagers reales con plantillas, mercado, puntos
y dos competiciones internas (Copa y Champions).

-   **Cliente:** un único archivo index.html (HTML, CSS y JavaScript sin
    framework, unos 1,4 MB). Se publica con GitHub Pages desde el repo
    daniviaworld/HeliosFantasy y se usa en el móvil como app instalada
    (con service worker).

-   **Backend:** proyecto Firebase helios-fantasy (Authentication,
    Firestore y Cloud Functions v2 en europe-west1) más GitHub Actions
    que ejecutan los scripts de scripts/.

-   **Despliegue:** index.html y scripts/ se suben a GitHub a mano; las
    Functions se despliegan desde una carpeta aparte con desplegar.bat.

-   **Forma de trabajo:** Francisco sube lotes acumulativos (un zip por
    tanda de cambios), no archivos sueltos. Este documento se escribe
    tras el lote 9.

-   **Situación a 3 de diciembre de 2026:** la jornada actual es la 15
    (arranca el 4 de diciembre). La jornada 23 se ha jugado por
    adelantado en dos partes (Real Sociedad--Real Madrid y
    Barcelona--Atlético el 2 de diciembre); el resto de la J23 se juega
    en enero.

## Arquitectura


La web (y la app Android, cuando esté completa) llama a las Cloud
Functions runDeals (clausulazos y ofertas al instante) y savePush
(avisos al móvil). Cada pieza hace un trabajo distinto:

-   **Cliente web.** Un único index.html con HTML, CSS y JavaScript sin
    framework. Lleva toda la interfaz y reglas de visualización
    (alineación, Copa, Champions, marcador flotante). El service worker
    sw.js va en modo *network-first* para que una versión nueva llegue
    siempre.

-   **Firebase.** Authentication para entrar, Firestore como única base
    de datos y Cloud Functions v2 en europe-west1 con Node 22, en plan
    Blaze.

-   **Servidor.** Los scripts de scripts/ se ejecutan igual en GitHub
    Actions y en Cloud Functions. Las Functions son puntuales; GitHub
    sirve de respaldo y es el único que lanza el catálogo semanal y la
    compilación del APK.

-   **Datos de LaLiga.** ESPN para marcadores y estadísticas,
    football-data.org para las jornadas oficiales, Biwenger para
    lesiones y sanciones, API-Football para el catálogo de jugadores.

-   **Repositorio** daniviaworld/HeliosFantasy: index.html, admin.html,
    privacidad.html, manifest.webmanifest, sw.js, iconos, scripts/,
    .github/workflows/ y android/.

## Reglas del juego

El juego sigue el modelo de Fantasy Marca/Comunio: cada mánager tiene
una plantilla real de LaLiga, puntúa con lo que hacen sus jugadores y
compra y vende en un mercado diario. El administrador de cada liga
ajusta casi todos los parámetros.

### Plantilla y alineación

-   Plantilla de 11 a 26 jugadores. Posiciones POR, DEF, MED y DEL, más
    un entrenador, que es un pseudo-jugador de posición ENT y puntúa por
    el resultado de su equipo: 5 si gana, 2 si empata, 0 si pierde.

-   Once con formación (por defecto 4-3-3), banquillo ordenado y
    sustituciones automáticas. El capitán es opcional por liga y puntúa
    doble.

-   Cada jugador solo juega en su posición. La multiposición está
    desactivada a propósito (MULTIPOS=false) hasta encontrar una fuente
    fiable.

-   Al empezar la jornada se congela el once con el que se puntúa (la
    pestaña Puntos). Lo que se edite después en Alineación vale para la
    jornada siguiente.

-   Quien tenga saldo negativo o menos de 11 jugadores alineados en ese
    momento no puntúa esa jornada.

### Puntos por jugador

Los datos salen de ESPN, partido a partido. Se ven en directo (cada
minuto mientras se juega) y quedan definitivos al terminar el partido.

  -----------------------------------------------------------------------
  Evento                                               Puntos
  ---------------------------------------------------- ------------------
  Gol de portero o defensa                             6

  Gol de mediocentro                                   5

  Gol de delantero                                     4

  Asistencia                                           3

  Más de 60 minutos jugados                            2

  Portería a cero (portero o defensa, más de 60 min)   4

  Penalti marcado / fallado                            3 / −2

  Tarjeta amarilla / roja                              −1 / −3

  Gol en propia puerta                                 −2

  Goles encajados (portero o defensa, más de 60 min),  −1 por cada 2
  desde la J11                                         

  Puntos Helios, desde la J11                          de 0 a 4
  -----------------------------------------------------------------------

Los puntos Helios suman paradas del portero (3, 5 o 7 paradas dan 1, 2 o
3), tiros a puerta sin gol (2 dan 1, 3 o más dan 2), 3 o más faltas
recibidas (+1) y victoria jugando los 90 minutos (+1), con tope de 4.
Las dos reglas nuevas solo cuentan desde la jornada 11; las anteriores
no se recalcularon. La fórmula está en FORMULA y V2_FROM de
results-lib.mjs.

### Dinero y mercado

-   El mercado dura 24 horas y cierra solo. Siempre hay al menos 18
    jugadores en él (la liga añade hasta 2 entrenadores). Solo se puede
    comprar a la liga o a un mánager que haya puesto al jugador a la
    venta; el buscador es solo de consulta.

-   Cada mánager puja en privado. Al cierre gana la puja más alta que
    cumpla el precio mínimo y que el comprador pueda pagar; empata el
    azar. Pierde la puja quien no tenga saldo, tenga la plantilla
    llena (26) o supere el límite de jugadores por club.

-   Endeudamiento: se puede gastar hasta un porcentaje del valor de la
    plantilla por encima del saldo (20 % por defecto, lo decide el
    admin).

-   Si un mánager pone un jugador en venta, no puede pedir más del 125 %
    de su valor de mercado. Una puja sobre un jugador de un mánager **no
    ficha directamente**: pasa a ser una oferta que el dueño debe
    aceptar en Mercado, Mis ops., Venta. Un mánager no puede vender si
    se queda con menos de 11 jugadores.

-   Si el dueño pone un jugador en el mercado, la liga le hace hasta 3
    ofertas, una por cierre; él acepta o no.

-   El valor de cada jugador sube o baja tras cada jornada según sus
    puntos: 12 o más, +10 %; de 8 a 11, +6 %; de 5 a 7, +3 %; de 1 a 4,
    sin cambio; 0 o −1, −3 %; −2 o menos, −6 %. Solo afecta a quien ha
    jugado y el valor mínimo es 0,16 M.

-   Prima por puntos: cada mánager cobra su puntuación de jornada
    multiplicada por un importe que fija el admin (0,01 M por punto por
    defecto). También hay una prima por cada jugador propio que entre en
    el 11 ideal de la jornada.

-   Los importes se muestran en euros enteros (800.000 €), nunca en
    millones con decimales.

### Clausulazos, ofertas y protección

-   Cláusula (desde el 9-12-2026, Functions 0.8.4 / app 0.9.7): al fichar
    por mercado u oferta queda en LO PAGADO (o el valor, si es más), sin
    multiplicador; tras un clausulazo, en lo pagado por él. Si el valor de
    mercado supera la cláusula guardada, la cláusula vigente es el valor
    (sube sola: `clauseOf`/`clauseIn` = max(pm.c, valor)). Los jugadores
    que nadie ha fichado (sin pm.c) siguen con valor × multiplicador de la
    liga (rules.clauseMult). El dueño puede subirla pagando la diferencia
    (con clauseDouble sube el doble de lo pagado) y blindar a un jugador
    48 horas, una vez por semana. Ajuste manual de una cláusula: workflow
    «Ajustar cláusula de un jugador» (scripts/fix-clause.mjs, prueba por
    defecto).

-   Todo jugador fichado, por mercado, oferta o clausulazo, queda
    protegido 14 días. Los clausulazos se pueden desactivar por liga.

-   Se puede ofrecer dinero y jugadores a otro mánager; la oferta caduca
    a las 48 horas si no se responde, y los dos jugadores implicados
    quedan protegidos.

-   No se puede hacer un clausulazo desde 24 horas antes del primer
    partido de la jornada hasta que empieza. El admin puede limitar los
    clausulazos hechos y recibidos por semana (de lunes a domingo, hora
    de Madrid) y los jugadores por club.

-   Existen las cesiones entre mánagers, con devolución automática al
    vencer el plazo.

### Jornadas y partidos adelantados

-   Cada partido se asigna a una jornada oficial (de football-data.org)
    y la jornada actual es la primera que aún no ha terminado.

-   Cuando un equipo juega antes de su jornada (como la J23 del 2 de
    diciembre), el once se congela antes del primer partido adelantado,
    sus puntos se suman a la jornada oficial y al total, y en la fecha
    real solo se suma lo que falte. Se rechazó contarlos en la jornada
    en curso y contarlos con el once de la fecha real, porque permitiría
    fichar a los mejores a posteriori.

-   Un partido aplazado mucho tiempo (por ejemplo, uno de la J8 pasado
    al 9 de diciembre) no retiene el cierre de su jornada.

### Sanciones y lesiones

-   Sanción automática por 5 amarillas (ciclo de 5) o por roja,
    calculada con los datos de ESPN y contrastada con Biwenger. Las
    amarillas anuladas por el Comité se descuentan con
    scripts/sanciones-anuladas.json.

-   Las lesiones salen de Biwenger; el admin puede marcar lesiones y
    sanciones a mano.

### Copa y Champions entre mánagers

Son competiciones internas de la liga, no partidos reales de Copa del
Rey ni Champions. El admin decide si la liga participa y en qué
jornadas. El formato es eliminatoria o fase de grupos más eliminatoria,
a partido único o ida y vuelta, y cada cruce se decide con los puntos de
la jornada. El campeón empieza la temporada siguiente con +20 M
(cantidad que fija el admin) y un distintivo. Mientras se juega, una
cápsula flotante muestra el marcador de tu cruce en todas las pantallas.

## Modelo de datos en Firestore

Todo el estado vive en Firestore (proyecto helios-fantasy). Hay tres
bloques: datos globales de LaLiga (los escribe solo el servidor), datos
de usuario y datos de cada liga (los escriben el servidor y los propios
mánagers desde la app). Las reglas de seguridad de Firestore no están en
el repositorio y no se han revisado nunca (ver Pendientes).

### Datos globales de LaLiga

  ----------------------------------------------------------------------------
  Documento          Contenido                             Lo escribe
  ------------------ ------------------------------------- -------------------
  catalog/main       players\[\] (a id de API-Football, n  sync-players.mjs,
                     nombre, t código de equipo, p         los lunes a las
                     posición, v valor en M, num dorsal) y 05:00 UTC
                     teams\[\] (c código, n nombre, i      
                     escudo).                              

  catalog/fixtures   season, round, offset, src (fd si el  results.mjs
                     calendario viene de                   
                     football-data.org, espn si no),       
                     matches\[\] compactos (h, a, d, st, r 
                     jornada oficial, adv si es            
                     adelantado), advRounds\[\],           
                     updatedAt.                            

  points/season      pl.{idApi}.j.{jornada} = puntos del   results.mjs
                     jugador en esa jornada y t = total;   
                     coach.{códigoEquipo} igual para       
                     entrenadores; done.{idPartido} =      
                     jornada ya procesada.                 

  points/s{r}        Desglose de estadísticas por jugador  results.mjs
                     en la jornada r, en un array          
                     compacto: minutos, goles,             
                     asistencias, penalti marcado, penalti 
                     fallado, amarilla, roja, propia       
                     puerta, portería a cero y, desde la   
                     J11, encajados, puntos Helios y goles 
                     contra.                               

  points/live        m: puntos en directo por partido      results.mjs
                     mientras se juega.                    

  points/ideal       r: el 11 ideal de cada jornada.       results.mjs

  points/avail       sus (sancionados), inj (lesionados),  results.mjs
                     injAt, waive (sanciones perdonadas).  

  points/unmatched   items: jugadores de ESPN que no se    results.mjs
                     han podido emparejar con el catálogo  
                     (se guardan los últimos 400).         
  ----------------------------------------------------------------------------

En todos los documentos el jugador se identifica con su id de
API-Football (a), no con la posición en la lista. La app convierte entre
ambos con toA y fromA; el resto del mundo habla siempre en ids a.

### Usuarios y acceso

  -----------------------------------------------------------------------
  Documento               Contenido
  ----------------------- -----------------------------------------------
  users/{uid}             Latido de cada usuario: uid, name, email,
                          lastSeen, plat (plataforma), mode, ver (versión
                          de la app), nl, tab, fav (equipo favorito),
                          created, opens.

  codes/{code}            Código de invitación: leagueId, adminUid.

  admins/{uid}            Marca de administrador global.

  pushSubs, pushLog       Suscripciones de notificaciones push y su
                          registro.

  system/runWorkflow      Cola para lanzar workflows de GitHub desde el
                          panel (solo admins).
  -----------------------------------------------------------------------

### Ligas: leagues/{id}

Campos: name, adminUid, adminName, code, memberUids\[\], rules{},
createdAt.

rules se rellena con mergeRules, que aplica estos valores por defecto:
anon:false, perDay:18, bonus:0.01, src:\'helios\', budget:40, cap:false,
clause:false, debt:20, ideal:0, clubMax:0, offerDays:2, lockDays:14,
clauseMult:1.5, clauseGiven:0, clauseTaken:0, clauseLock:true,
clauseDouble:false, copa:null, cl:null, inj:{}, sus:{}, start:\'random\'
(también puede ser \'draft\'). Copa y Champions viven dentro de rules
como {on, uids, rounds, legs 1\|2, seed, fmt \'ko\'\|\'groups\'}.

Subcolecciones:

  -----------------------------------------------------------------------
  Ruta                             Contenido
  -------------------------------- --------------------------------------
  members/{uid}                    El equipo de cada mánager (tabla de
                                   abajo).

  market/state                     end (cierre del mercado), round,
                                   values (valor actual por jugador),
                                   listings (jugadores a la venta, de la
                                   liga o de mánagers), vr.

  market/draft                     status del draft cuando la liga
                                   empieza en modo draft.

  bids/{uid}                       Pujas privadas: {uid, round,
                                   bids:{idA: importe}}.

  bidpub/{uid}                     Qué jugadores ha pujado cada uno, sin
                                   importes: {uid, round, ids\[\]}. Es lo
                                   único que ven los demás.

  deals/{id}                       Operaciones: type (cpu, offer, clause,
                                   swap o loan), buyer, buyerName,
                                   seller, sellerName, a, amount, n,
                                   status, ts y fromBid si nace de una
                                   puja.

  news/{id}                        Avisos: ts, k (tipo: mercado, fichaje,
                                   swap, jornada, primas, roja,
                                   amarillas), to (uid destinatario o
                                   null si es para todos), a, tr, x
                                   (texto).

  rounds/{r}                       Foto al empezar la jornada r: elig por
                                   mánager (ok, n, neg, lu, cp, co, bn,
                                   rl) y start.

  rounds/a{r}                      Foto de los partidos adelantados de la
                                   jornada r: ar, adv:true, at, start,
                                   elig.

  clausulazos/{id}                 Registro de clausulazos (wk semana,
                                   buyer, seller, ...) para aplicar los
                                   límites semanales.

  announce/{art, artl, j{N}, l{N}} Carteles editables por el admin
                                   (anuncios y resúmenes de jornada).
  -----------------------------------------------------------------------

### Documento de mánager: leagues/{id}/members/{uid}

Lo escribe la app con set(payload) **sin merge**: el documento se
reemplaza entero, así que cualquier cliente nuevo tiene que enviar todos
estos campos. El servidor, en cambio, lo toca con update parcial
(primas, cobros, traspasos).

  -----------------------------------------------------------------------
  Campo                           Significado
  ------------------------------- ---------------------------------------
  uid, name, fav                  Identidad y equipo favorito.

  v                               Versión del formato; 2 en ligas con
                                  jugadores reales. Obligatorio.

  rev                             Contador de revisión; la app solo
                                  acepta cambios con rev mayor que el
                                  suyo.

  cash                            Saldo en millones.

  squad\[\]                       Plantilla: ids a.

  lineup{POR,DEF,MED,DEL}         Once titular por línea, ids a.

  formation                       Por ejemplo 4-3-3.

  bo\[\]                          Orden del banquillo.

  role{a:posición}                Posición con la que juega cada uno.

  coach, cap                      Entrenador y capitán (id a o null).

  selling{a:precio}               Jugadores puestos a la venta con su
                                  precio pedido.

  saved                           Si el once está guardado.

  tot, j                          Total de puntos y puntos de la última
                                  jornada.

  rp{jornada:puntos}              Puntos de cada jornada cerrada.

  adv{jornada:puntos}             Puntos de los partidos adelantados ya
                                  liquidados.

  r0                              Primera jornada en la que puntúa el
                                  mánager.

  pm{a:{c,s}}                     Por jugador: c cláusula y s fin del
                                  blindaje.

  shAt                            Instante del último blindaje (límite de
                                  uno por semana).

  bp{jornada:true}, ip{jornada:n} Primas por puntos ya cobradas y 11
                                  ideal ya cobrado (nº de jugadores),
                                  para no pagar dos veces.

  ln, lo                          Cesiones recibidas y prestadas.

  cup, cl                         Estado del mánager en Copa y Champions
                                  (insignias).

  pf\[\], pfT                     Jugadores favoritos (ids a) y fecha de
                                  su última edición.

  ph                              Foto de perfil.

  dr                              Está en fase de draft.

  val, pl                         Valor de la plantilla y número de
                                  jugadores (los lee la clasificación sin
                                  descargar squad).

  pd{jornada:uid}, pdT            Quiniela: a quién apuesta el mánager
                                  como ganador de cada jornada (solo
                                  cuenta para el logro Adivino, sin
                                  dinero) y fecha del último cambio, que
                                  decide qué copia gana entre
                                  dispositivos. Opcionales (desde la web
                                  de diciembre de 2026 y la app 0.5.0).
  -----------------------------------------------------------------------

Carnet de mánager (web de diciembre de 2026 y app 0.6.3): users/{uid}
guarda, además de la ficha de conexión, cr{ligaId_temporada:{n, ss, j,
g, s, b, lg, cup, cl, lc, pos, of, at}} (una entrada por liga y
temporada, se escribe con merge en beat()), crx (puntos de carrera) y
crc (categoría). Puntos de carrera: jornada +1, 1.º/2.º/3.º de jornada
+6/+3/+2, logro +8, Copa o Champions +25, liga ganada al final +40,
cada liga +5, cada temporada +15. Categorías: Debutante 0, Aficionado
30, Promesa 80, Profesional 160, Veterano 280, Élite 450, Leyenda 700.
Cada uno lee su propia ficha (regla de users). Nº de mánager = HF- y dos
FNV-1a del uid en base 36 (igual en web y app).

Soporte y contacto: colección support/{id} con {uid, name, email, k
(bug/idea/duda/otro), w (dónde), x (texto, 10-2000), tech (opcional),
lid, ln, ts, st:'new', plat, ver}. El mánager crea y lee solo los suyos;
los administradores (/admins) los ven en admin.html y solo cambian st
(seen/done), re (respuesta) y rts. Si la escritura falla, la app y la
web ofrecen mandarlo por correo a daniviaworld@gmail.com.

La regla que no se puede romper: el formato de members lo comparten la
web y los scripts del servidor. Cambiar un nombre de campo en un sitio
sin cambiarlo en el otro corrompe la liga.

## Lógica del servidor

La app web solo guarda lo que decide cada mánager (alineación, pujas,
ofertas). Todo lo que depende del reloj o de varios jugadores a la vez
lo hace el servidor, con dos ejecutores que comparten el mismo código:
GitHub Actions (cada 5 minutos, con retrasos de hasta 20 minutos) y
Cloud Functions (cada 1 o 10 minutos, puntuales). Los scripts son
idempotentes, así que pueden coincidir sin duplicar nada.

### Scripts de scripts/

  -----------------------------------------------------------------------
  Script                      Qué hace
  --------------------------- -------------------------------------------
  results.mjs                 Descarga calendario y partidos de ESPN,
                              calcula puntos de jugadores y entrenadores,
                              guarda catalog/fixtures y points/\*,
                              calcula el 11 ideal, sancionados y
                              lesionados, y cierra las jornadas de cada
                              liga (ver abajo).

  results-lib.mjs             Lógica pura: FORMULA de puntos,
                              parseSummary, makeMatcher (empareja
                              jugadores de ESPN con el catálogo, con
                              aliases.json), assignRounds, markAdvanced,
                              coreMatches, planSuspensions, lesiones.

  rounds-lib.mjs              Fotos de jornada (planRound, planAdvRound),
                              sustituciones automáticas (subsFor),
                              liquidación (planSettle, planAdvSettle,
                              totalPts), prima por puntos (planBonus) y
                              11 ideal (idealXI, payIdeal).

  market-run.mjs              runMarket: cierra los mercados vencidos,
                              crea el siguiente y hace la foto de la
                              jornada. Lo usan market.mjs y la Function
                              marketTick.

  market-lib.mjs              planClose (adjudicación de pujas),
                              pointFactor y roundMoves (cambio de valor),
                              newCpuListings, initialState.

  deals.mjs y deals-lib.mjs   planAll: clausulazos, ofertas aceptadas o
                              caducadas, protección y cesiones.

  sync-players.mjs            Cada lunes actualiza catalog/main desde
                              API-Football y los ficheros manuales
                              (posiciones-manuales.json,
                              precios-manuales.json).

  live-run.mjs                Puntos provisionales en directo
                              (points/live); solo trabaja si hay un
                              partido en juego o a punto de empezar.

  probe-\*.mjs                Sondas de diagnóstico de las fuentes de
                              datos.

  test-\*.mjs, fakedb.mjs     Pruebas automáticas con un Firestore
                              simulado.
  -----------------------------------------------------------------------

### Cómo funciona results.mjs, paso a paso

1.  **Calendario.** Si hay FOOTBALL_DATA_KEY, la jornada oficial de cada
    partido sale de football-data.org (cada pareja local-visitante juega
    una vez por temporada). Si no, se deduce de ESPN con la mediana de
    partidos jugados. jornadas-manuales.json fija a mano partidos
    concretos como red de seguridad. Después markAdvanced marca los
    adelantados.

2.  **Puntos.** Para cada partido terminado y aún no procesado
    (season.done) se lee el resumen de ESPN, se empareja cada jugador
    con el catálogo y se suma a points/season y a points/s{r}. Lo que no
    se empareja va a points/unmatched y se acredita cuando se pueda.

3.  **En directo.** Partidos en juego dan puntos provisionales en
    points/live, sin tocar la temporada.

4.  **11 ideal** de cada jornada terminada, en points/ideal.

5.  **Sancionados y lesionados** en points/avail: sanciones por
    amarillas y rojas con planSuspensions, contrastadas con Biwenger;
    lesiones desde ESPN y Biwenger.

6.  **Cierre de jornadas en el servidor**, liga por liga: planAdvSettle
    liquida la primera parte de las jornadas con adelantados; planSettle
    cierra las jornadas completas y rellena rp, tot y j de los mánagers
    que no han abierto la app; planBonus paga la prima por puntos y
    payIdeal la del 11 ideal. Escribe con update parcial en
    members/{uid}, sube rev y deja un aviso primas en news.

El resultado de un partido nunca se da por bueno si ESPN no responde: se
reintenta y, si falla, no se escribe un hueco.

### Mercado y operaciones

-   **Cierre del mercado** (planClose, dentro de una transacción):
    ordena las pujas por importe (empate al azar), comprueba saldo con
    endeudamiento, plantilla máxima, límite por club y plantilla mínima
    del vendedor, adjudica, actualiza valores, crea las ofertas de la
    liga (CPU_OFFERS=3) y publica los avisos. Una puja ganadora sobre un
    jugador de un mánager genera una oferta (deals tipo offer, con
    fromBid) en lugar de una venta directa. Los jugadores de la liga sin
    pujas bajan un 3 % y con pujas suben.

-   **Foto de la jornada** (planRound): al empezar la jornada se guarda
    en rounds/{r} quién cumple (elig: saldo no negativo y al menos 11
    alineados) y con qué once puntúa. Para adelantados se hace
    rounds/a{r}.

-   **Clausulazos, ofertas y cesiones** (planAll): se ejecutan y caducan
    con las reglas de protección, bloqueo previo a la jornada y límites
    semanales. La Function runDeals los ejecuta al momento cuando
    alguien actúa; el workflow deals.yml es el respaldo.

-   Todo el cierre del mercado es transaccional, así que Functions y
    GitHub pueden coincidir sin duplicar fichajes.

### Workflows de GitHub Actions

  ---------------------------------------------------------------------------
  Workflow           Cuándo             Qué hace
  ------------------ ------------------ -------------------------------------
  results.yml        Cada 5 minutos;    Ejecuta results.mjs (secretos:
                     también a mano con FIREBASE_SERVICE_ACCOUNT,
                     dry_run, full y    FOOTBALL_DATA_KEY, API_FOOTBALL_KEY).
                     avail              

  market.yml         Cada 5 minutos     Respaldo de marketTick.
  («Cerrar                              
  mercados»)                            

  deals.yml          Cada 5 minutos     Respaldo de runDeals.

  sync-players.yml   Lunes 05:00 UTC    Actualiza el catálogo.

  android.yml        A mano             Compila y firma el APK y lo publica
                                        en una release con la etiqueta
                                        app-v{versión}.

  probe-\*.yml       A mano             Diagnóstico de fuentes.
  ---------------------------------------------------------------------------

### Cloud Functions (Firebase, v2, europe-west1, Node 22)

  ------------------------------------------------------------------------
  Función       Tipo                 Qué hace
  ------------- -------------------- -------------------------------------
  marketTick    Cada 1 minuto        Ejecuta runMarket; envía avisos push
                                     de mercado y de favoritos.

  liveTick      Cada 1 minuto        Ejecuta live-run.mjs para los puntos
                                     en directo.

  resultsTick   Cada 10 minutos      Lanza results.mjs como proceso
                                     aparte; solo si hay partidos cerca
                                     (si no, una vez por hora). No se
                                     ejecuta si el calendario usa
                                     football-data.org y la función no
                                     tiene FOOTBALL_DATA_KEY, para no
                                     cambiar la numeración de jornadas.

  runDeals      Llamable             Ejecuta clausulazos y ofertas de una
                                     liga en una transacción.

  savePush,     Llamables            Guardan la suscripción push de un
  favPing,                           usuario, avisan de eventos de sus
  pushTest                           jugadores favoritos y envían una
                                     notificación de prueba.

  runWorkflow   Llamable, solo       Lanza un workflow de GitHub desde el
                admins               panel de control, con el token
                                     guardado como secreto de Firebase.
  ------------------------------------------------------------------------

Las Functions se despliegan con desplegar.bat desde una carpeta aparte
(fnout/functions) que contiene copias de los scripts del repositorio. Si
se cambia results-lib.mjs, rounds-lib.mjs, market-lib.mjs o
deals-lib.mjs, hay que volver a desplegar las Functions o el servidor
tendrá dos versiones de la lógica.

### Fuentes de datos

-   **ESPN** (sin clave): marcadores, resúmenes de partido con
    estadísticas, lesiones de algunos equipos.

-   **football-data.org** (clave en secretos de GitHub): jornadas
    oficiales del calendario.

-   **Biwenger**: estado de jugadores y contraste de sanciones.

-   **API-Football**: catálogo de jugadores. El plan gratuito no tiene
    la temporada 2026, así que el catálogo se mantiene con
    sincronización semanal y ficheros manuales.

Los códigos de equipo siguen el catálogo (estilo API-Football; el Real
Madrid es REA).

## Decisiones tomadas y por qué

### Producto

-   **Comunio y Fantasy Marca como modelo.** Mercado de 24 h, cláusulas,
    banquillo, puntos y pestañas inferiores como en Fantasy Marca (Mis
    ligas, Clasificación, Equipo, Mercado, Actividad). Francisco juega
    en LaLiga Fantasy con estos amigos y quiere sustituir los anuncios y
    el grupo de WhatsApp.

-   **Todo real:** nombres, precios, fotos de jugadores y escudos. Fue
    condición explícita: sin imágenes reales paraba el proyecto.

-   **El administrador manda.** Quien crea la liga es su admin, genera
    el código de invitación y decide capitán, clausulazos,
    endeudamiento, primas, límites semanales, Copa y Champions. Solo el
    admin puede borrar la liga; cualquiera puede abandonarla. El admin
    puede deshacer un fichaje equivocado.

-   **Lo que no se ve de los rivales:** al pulsar un mánager se abre su
    equipo (Plantilla y Puntos) sin su dinero.

-   **Importes en euros enteros** (800.000 €) y confirmación antes de
    cualquier acción con dinero, como subir una cláusula.

-   **Sencillo de ver:** el usuario repite que no quiere lío. Los avisos
    van en el sitio donde ya mira (Actividad y Alineación llevan el
    aviso de partidos adelantados, no solo la pestaña Puntos).

-   **Extras que pidió:** tema claro u oscuro (un amigo con iPhone lo
    quiere oscuro), marca dorada de fundador, equipo favorito que
    colorea la tarjeta, jugadores favoritos con aviso al móvil, La
    Gaceta Helios (portada tras cada jornada), medallas, carteles
    editables de Copa y Champions, política de privacidad.

### Reglas de juego

-   **Mercado:** solo se compra a la liga o a un mánager que haya puesto
    al jugador a la venta; el buscador es de consulta. El precio pedido
    no puede pasar del 125 % del valor para evitar precios absurdos. Una
    puja sobre un jugador de un mánager genera una oferta que el dueño
    acepta, para que no funcione como un clausulazo encubierto.

-   **Protección:** 14 días tras cualquier fichaje; blindaje de 48 h una
    vez por semana; cláusula inicial de valor × 1,5; bloqueo de
    clausulazos desde 24 h antes del primer partido de la jornada, como
    en Fantasy.

-   **Endeudamiento** como un porcentaje del valor de la plantilla que
    fija el admin. Con saldo negativo o menos de 11 alineados al empezar
    la jornada no se puntúa.

-   **Valores que se mueven con los puntos** de las últimas jornadas,
    como en Fantasy; los porcentajes los eligió Claude y el usuario los
    dejó así.

-   **Plantillas iniciales equilibradas,** solo para mánagers nuevos;
    las ya creadas se quedan como están.

-   **Puntos:** reglas nuevas (goles encajados y puntos Helios) solo
    desde la jornada 11, sin recalcular las anteriores.

-   **Una posición por jugador:** se desactivó la multiposición
    (MULTIPOS=false) hasta tener una fuente fiable.

-   **Partidos adelantados:** el once se congela antes del primer
    adelantado y sus puntos van a su jornada oficial. Se rechazaron las
    otras dos opciones porque abren la puerta a fichar a los mejores a
    posteriori. Copa, Champions y clasificación siguen igual.

-   **Copa y Champions son internas** entre mánagers, a partir de los
    puntos de jornada. La Copa pasó de 3 rondas a ida y vuelta y a fase
    de grupos porque se hacía corta. La Champions copia el esquema con
    pantalla de estilo Champions League. El campeón recibe +20 M y un
    distintivo la temporada siguiente en cualquier liga.

-   **Economía de referencia:** en Fantasy se empieza con 100 M,
    plantilla de 90--100 M y 60 puntos dan 6 M. El usuario quiere ese
    orden de magnitud para que el sistema de fichajes se sostenga.

### Técnica

-   **Un solo index.html en GitHub Pages**, sin framework ni build:
    prototipar rápido y desplegar subiendo un archivo. Es la causa de
    que el cliente pese 1,4 MB.

-   **Firebase en plan Blaze** (de pago por uso) para tener Cloud
    Functions que ejecuten clausulazos, ofertas y cierres al momento.

-   **Fuentes de datos gratuitas y automáticas:** ESPN,
    football-data.org y Biwenger. API-Football gratuito no incluye la
    temporada 2026 y el usuario no pagará 19 € al mes. Principio
    constante: nada manual; las correcciones deben hacerlas la app o el
    servidor. Las marcas manuales de lesiones y sanciones del admin se
    aceptaron solo como solución provisional.

-   **Dos ejecutores para lo mismo:** Cloud Functions (puntuales, cada
    minuto) y GitHub Actions (respaldo, a veces con 20 minutos de
    retraso). Los scripts son idempotentes y el cierre del mercado es
    transaccional, así que pueden coincidir.

-   **Lógica en módulos puros** (\*-lib.mjs) con pruebas automáticas y
    un Firestore simulado (fakedb.mjs), para cambiar reglas sin romper
    la liga en marcha.

-   **Entregas en lotes acumulativos:** Francisco recibe un zip
    verificado por tanda (lote 3 al 9 hasta ahora), con la consigna *no
    romper nada*.

-   **Panel de control aparte** (admin.html): conexiones, usuarios y
    ligas, de solo lectura salvo el botón que actualiza lesionados y
    sancionados. El token de GitHub vive como secreto de Firebase y
    nunca en la web.

-   **App nativa en Kotlin para Android,** descargable con un código
    corto de Downloader y autoactualizable desde la propia app (como
    Danivia Home y Momentos). Los iPhone siguen con la web. Compilación
    con GitHub Actions, sin Android Studio. Debe acabar siendo idéntica
    a la web en diseño y funciones.

## Bugs conocidos y ya corregidos

### Abiertos o con límites conocidos

  -----------------------------------------------------------------------
  Problema                       Detalle y efecto
  ------------------------------ ----------------------------------------
  Economía en manos del cliente  Cada mánager escribe su propio cash,
                                 squad y lineup en members/{uid}. Alguien
                                 técnico podría dárselo. Tampoco está
                                 oculto de verdad el dinero de los
                                 rivales: se esconde en la app pero sigue
                                 guardado y legible.

  Reglas de Firestore sin        No están en el repositorio y nunca se
  revisar                        han auditado.

  Jugadores de ESPN sin          Unos 30--40 en points/unmatched, casi
  emparejar                      todos fuera del catálogo. Mientras no se
                                 emparejan no suman puntos. Carreras y
                                 Altimira se arreglaron el 2 de diciembre
                                 con aliases.json (ids de ESPN 310637 y
                                 308006), pero los puntos que ya se
                                 cerraron en jornadas pasadas no se
                                 recalculan (planSettle salta las
                                 jornadas cerradas).

  Lesiones de ESPN               La fuente devuelve datos de 0 de los 20
                                 equipos, así que las lesiones dependen
                                 de Biwenger.

  Retrasos de GitHub Actions     El cron llega a tardar 20 minutos o más.
                                 Por eso existen marketTick, liveTick y
                                 resultsTick.

  resultsTick inactiva sin clave Si el calendario viene de
                                 football-data.org y la Function no tiene
                                 FOOTBALL_DATA_KEY, no se ejecuta para no
                                 cambiar la numeración de jornadas.
                                 Entonces manda el workflow de GitHub.

  Catálogo de jugadores          Valverde con posición errónea y Yuri con
                                 precio erróneo, pendientes de corregir
                                 en los ficheros manuales
                                 (posiciones-manuales.json,
                                 precios-manuales.json).

  Vista de escritorio            El usuario dijo que se ve «algo
                                 desorganizada»; no se llegó a revisar.

  Prueba antigua webtest.js      Falla también con la versión publicada
                                 (las funciones no son globales). Es un
                                 problema de la prueba, no de la app.
  -----------------------------------------------------------------------

### Corregidos (por si reaparecen)

-   **Amarilla anulada de Konaté.** El Comité anuló una tarjeta y la
    sanción automática seguía contando. Se añadió
    sanciones-anuladas.json, que planSuspensions usa como ajuste (adj).

-   **Falso adelantado en la J6.** markAdvanced marcaba como adelantados
    partidos que solo estaban aplazados. Ahora no toca jornadas ya
    terminadas por completo (maxDone) salvo las que ya estaban marcadas
    mientras estaban pendientes (keep), y una jornada solo sirve de
    referencia si tiene al menos 6 partidos.

-   **Partido aplazado que retiene el cierre.** Un partido muy aplazado
    (uno de la J8 pasado al 9 de diciembre) ya no impide cerrar su
    jornada: coreMatches ignora los partidos tardíos (isLate) y los
    adelantados.

-   **Aviso de adelantados invisible** (lote 8). Solo aparecía en
    Puntos. Ahora sale en Actividad y en Alineación, y se oculta solo
    cuando acaba la parte adelantada.

-   **Precios pedidos absurdos** al poner un jugador a la venta: tope
    del 125 % del valor.

-   **Precios mal cruzados** (Fermín mal valorado): se corrigió el cruce
    de nombres entre el catálogo y la fuente de precios.

-   **Marcador flotante de Copa y Champions** (lote 9): se probó con un
    Firestore simulado y capturas; quedaron arreglados el ancho de la
    columna de etiqueta (84px) y el comportamiento cuando falla la
    lectura de datos.

### Lecciones de proceso

-   Conviene comprobar en el código antes de afirmar dónde aparece algo
    o qué ejecutor hace cada trabajo. Dos respuestas hubo que
    corregirlas: el aviso de adelantados no salía en Inicio, y desplegar
    las Functions no era imprescindible para la foto de las 19:00,
    porque el workflow de GitHub la hace como respaldo cada 5 minutos.

-   El cliente es un solo archivo: un fallo de sintaxis lo rompe todo.
    Antes de entregar cada lote se pasan las pruebas automáticas y se
    abre en un navegador de prueba.

## Cosas pendientes y riesgos abiertos

### Esta semana

-   **10-12-2026: clausulazo deshecho por un móvil.** Danixino clausuló a
    Giuliano Simeone (2,93 M) y el móvil de DaniviaWorld guardó su ficha
    vieja encima (set sin merge, mismo rev): quedó en dos plantillas.
    Reparado con el workflow «Reparar jugador repetido en dos plantillas»
    (scripts/fix-dup.mjs, sin jugador = solo lista). Arreglo de fondo en
    firestore.rules: tu ficha solo se actualiza con rev >= el del servidor.
    Reglas publicadas con el workflow «Publicar reglas de Firestore»
    (scripts/publish-rules.mjs, prueba por defecto: enseña diferencias y
    compila sin activar). Ya no hace falta publicarlas a mano en la consola.

-   **Tras cerrar la J16 (decidido el 10-12-2026):** revisar puntos en
    directo y cierre (tramos de valor, Gaceta, 11 ideal por foto) y luego
    hacer los opcionales: texto de «Ofertas anónimas», push desde el panel
    de admin, sincronización de jugadores con ESPN si Biwenger falla y
    economía en el servidor (este último, grande y con calma).

### También para el lunes 7 de diciembre (fuera de jornada)

-   **Texto del interruptor «Ofertas anónimas»** (web y app): aclarar que
    también oculta quién ficha en Actividad. Las pujas del mercado son
    siempre anónimas («1 puja, 2 pujas»). Pasó el 6-12: estaba encendido
    en Helios 2.0 sin querer y los fichajes salían como «Un mánager»; el
    usuario lo apagó. Opcional: que los fichajes ya cerrados salgan
    siempre con nombre aunque esté encendido (market-lib/deals-lib →
    redesplegar Functions).

-   **Notificación push desde el panel de admin** (admin.html, pestaña
    Ligas, junto a «Enviar aviso»): mandar una notificación al móvil de
    todos los mánagers de una liga (o de todas). Necesita una Function
    nueva (p. ej. `adminPush({lid|all, x})`) que compruebe admins/{uid},
    use sendPush de push.js (Web Push + FCM) y limite el texto; pedir
    confirmación antes de enviar. Redesplegar Functions (desplegar.bat).

-   **Estadio del mánager: HECHO el 6-12 (web y app 0.7.0).** Se guarda en
    `stadiums/{uid}` = {n (≤30), at}, lo leen todos y cada uno escribe el
    suyo (regla en firestore.rules: hay que publicarla). Sin nombre →
    «Estadio de {nombre}». Local: grupos y partido único en casa de t.a;
    ida y vuelta, ida en t.a y vuelta en t.b. Sale en el perfil, la
    cápsula (cplTies → hu/home/st), la intro y la pantalla del duelo.
    También en los cuadros de Copa/Champions (app 0.7.1), no en la Gaceta.

### Sincronización de jugadores en modo «solo añadir» (7-12-2026, app 0.7.5)

-   sync-players.mjs ya no borra a nadie ni cambia precios: conserva
    precio, posición y dorsal de los que ya están (solo actualiza su club),
    añade los nuevos con su precio inicial y marca con `x: 1` («No
    disponible», campo opcional nuevo del catálogo) a los que ya no salen
    en ninguna plantilla, para que su dueño los venda. Los códigos de equipo
    se reutilizan del catálogo actual. Si salen más de 60 de golpe, no
    guarda nada (FORCE=1 para forzar).
-   Lanzado a mano, el workflow «Sincronizar jugadores» va en modo prueba
    por defecto (no guarda; enseña nuevos, cambios de club y salidas).
-   Web y app: insignia gris ✕ y texto «No disponible: ha salido de LaLiga».
-   market-lib.mjs: el mercado no vuelve a sacar jugadores con `x`.
    **Hay que redesplegar las Functions (desplegar.bat).**
-   Falta: reactivar la cuenta de API-Football (suspendida) y hacer una
    pasada de prueba antes de guardar.

### Precios de mercado, plantillas y fotos (lunes 7 o martes 8 de diciembre de 2026)

Revisión hecha el 6-12-2026 (sin tocar nada, en plena jornada). Hacerlo
**fuera de jornada** y **sin perjudicar las competiciones en juego**
(ligas, Copa, Champions, Liga de ligas, pujas y cláusulas abiertas).

**Decisiones del usuario:**
-   Precios **de la misma fuente que usan las apps de mánager**
    (Fantasy/Comunio/Biwenger), no del modelo propio. Candidata:
    cf.biwenger.com/api/v2/competitions/la-liga/data (ya se usa para
    lesiones y sanciones; trae el precio de cada jugador, diario).
    Mirar también si hay fuente pública de LaLiga Fantasy.
-   **Precio igual en todas las ligas** (hoy cada liga lleva el suyo en
    market/state.values con pointFactor y subidas/bajadas por pujas).
-   Fotos: el usuario ve la gran mayoría; algunas faltan.

**Problemas encontrados:**
1.  **API-Football suspendida** («Your account is suspended»): catálogo
    congelado, ~30 jugadores reales sin existir en el juego (Djené, Oso,
    Gustavo Puerta, Chupete, Youssef Lekhedim, Kareem Tunde, Umaru,
    Teun Gijselhart, Xanet Olaiz, Christian Imga, Juani…). Arreglar
    antes del mercado de invierno (enero). Solo AÑADIR jugadores nuevos,
    nunca cambiar ids `a` existentes (ESPN o Biwenger como fuente).
2.  Precios iniciales: 289 de Transfermarkt, 162 por defecto (0,8/1/1,2/1,5
    M), 40 dudosos, 150 con otro club en el archivo. La pasada semanal ya
    no cambia nada.
3.  El valor por liga se acumula sin techo ni vuelta a la media.
4.  La cláusula (pm.c) se fija al comprar y no sigue al valor.
5.  Posiciones erróneas (p. ej. Valverde como DEF; solo hay corrección
    manual para Vinícius en posiciones-manuales.json).
6.  Fotos del CDN media.api-sports.io (cuenta suspendida): los nuevos
    no tendrán foto. Valorar copiarlas a nuestro servidor o usar ESPN/Biwenger.
7.  Lesiones de Biwenger: 11 de 71 sin emparejar (rodrygo, odriozola…).

**Plan propuesto (consultar antes de cada paso con dinero):**
1.  Emparejar catálogo ↔ Biwenger por nombre+club (tabla de equivalencias
    guardada, revisando dudosos a mano).
2.  Precio global en un doc nuevo (solo campos añadidos), escalado al
    presupuesto del juego; web y app lo leen igual. Decidir con el usuario
    qué pasa con los valores por liga actuales y con las cláusulas ya
    fijadas (no cambiar dinero de nadie sin confirmación).
3.  Alta de jugadores nuevos y corrección de posiciones.
4.  Fotos de respaldo.
5.  Redesplegar Functions si cambian results-lib/rounds-lib/market-lib/deals-lib.

-   **Subir el lote 9 a GitHub** (marcador flotante de Copa y
    Champions). Está entregado pero no consta que se haya subido. Cuando
    llegue una jornada con Copa o Champions hay que comprobar con datos
    reales que la cápsula aparece y desaparece al acabar el cruce.

-   **Seguimiento de la J23 adelantada:** comprobar que los puntos de
    Real Sociedad--Real Madrid y Barcelona--Atlético se suman a la J23 y
    al total, y que en enero solo puntuará el resto.

-   **Jugadores sin emparejar:** revisar points/unmatched y añadir los
    alias que falten en scripts/aliases.json.

-   **Recalcular jornadas cerradas** de Carreras y Altimira si el
    usuario lo quiere (se ofreció, sin decisión).

### Seguridad y fiabilidad

-   **Revisar y guardar en el repositorio las reglas de seguridad de
    Firestore** (hoy no están en el código).

-   **Mover la economía al servidor:** que cash, squad y lineup solo los
    cambie una Function y que el dinero de los rivales no sea legible.
    Es lo que impide hacer trampas. Es un cambio grande: la web actual
    escribe esos campos directamente.

-   **Verificación en dos pasos de GitHub antes del 18 de diciembre de
    2026**, que GitHub exige a la cuenta.

-   **Renovar el token** que usa runWorkflow (caduca al año de crearlo).

-   **Añadir FOOTBALL_DATA_KEY a las Functions** (opcional): sin ella
    resultsTick no corre cuando el calendario es de football-data.org y
    todo depende del cron de GitHub.

### Producto

-   **Economía de las primas:** el valor por defecto de bonus es 0,01 M
    por punto, pero en Fantasy 60 puntos dan 6 M (0,1 M por punto).
    Comprobar qué tiene configurado la liga y ajustarlo si la economía
    se queda corta.

-   **Oferta de cesión** como en Fantasy Marca: no implementada aunque
    las cesiones entre mánagers existen.

-   **Posiciones y precios del catálogo:** revisar Valverde (posición) y
    Yuri (precio).

-   **Multiposición:** desactivada hasta encontrar una fuente fiable.

-   **Vista de escritorio** más ordenada (comentario del usuario sin
    revisar).

-   **Actualización de lesionados y sancionados** desde el móvil: ya hay
    botón en el panel. Pendiente que las correcciones, como tarjetas
    anuladas, las haga la app sola y no a mano.

-   **Panel de control** (admin.html): hoy de solo lectura; el usuario
    pidió dejarlo así por ahora.

-   **Supercopa y Supercopa de Europa (idea para más adelante, NO
    hacer todavía).** Primero hay que probar unas jornadas la Liga de
    ligas. Entre dos ligas con un cruce activo de la Liga de ligas
    (lclash st 'on'): Supercopa = campeón de Copa de una liga contra el
    de la otra; Supercopa de Europa = lo mismo con los campeones de
    Champions. Decidido por el usuario (5 dic 2026):
    -   **Opción A:** se juega en cuanto las dos ligas tienen campeón,
        en la misma temporada (al año siguiente los equipos serían muy
        distintos).
    -   La **jornada 38 es la fecha límite** de las supercopas, así que
        habría que impedir que la Copa y la Champions de una liga
        terminen en la última jornada.
    -   Idea técnica: un admin la propone y el otro acepta (como lclash);
        partido a una jornada (o ida y vuelta) con los puntos de la
        alineación y capitán doble; lo resuelve el servidor en una
        colección nueva (solo campos nuevos) con su regla de Firestore;
        tarjeta, animación de entrada y medalla en la sala de trofeos.

### App Android (Kotlin)

-   Esqueleto de 13 archivos (unas 1.700 líneas) con inicio de sesión,
    ligas, clasificación, equipo, mercado con pujas y actividad, y
    autoactualización. Está pausado.

-   Faltan Puntos y directo, Copa y Champions, clausulazos, ofertas y
    cesiones, favoritos, avisos push, partidos adelantados y marcador
    flotante. La primera versión instalada en el móvil le pareció poco
    parecida a la web.

-   La meta es una app **idéntica** a la web y entregada completa, no
    pantalla a pantalla (el plan de trabajo está en la guía de portado,
    más abajo).

## Guía para portar la app a Android

Objetivo del usuario: una app nativa en Kotlin, **idéntica a la web** en
diseño y funciones, descargable con un código corto de Downloader y que
se actualice sola. Los iPhone siguen con la web. La primera versión
instalada le pareció poco parecida, y pidió recibirla completa y no
pantalla a pantalla.

### La idea que lo simplifica

El servidor ya hace casi todo lo difícil: puntos, cierre de mercado,
clausulazos, primas y fotos de jornada. La app Android solo tiene que
**leer los mismos documentos de Firestore, pintarlos igual que la web y
escribir unos pocos documentos**. No hay que reimplementar el cálculo de
puntos de cada partido ni el mercado.

Una alternativa que garantiza la paridad desde el primer día es envolver
la web publicada en un WebView con la autoactualización y las
notificaciones nativas. No es lo que pidió, pero conviene tenerla
presente como plan B si la paridad visual se alarga.

### Qué se reutiliza tal cual

-   **Firebase:** el mismo proyecto helios-fantasy, la misma
    autenticación y el mismo Firestore (sección de modelo de datos). Los
    usuarios de Android y de la web comparten ligas.

-   **Todo el servidor:** scripts, workflows y Functions no cambian,
    salvo las notificaciones push (más abajo).

-   **Funciones llamables** runDeals, savePush, favPing y pushTest, en
    la región europe-west1.

-   **Recursos:** logo, escudos y fotos (las URL salen del catálogo) y
    las fuentes Barlow y Barlow Condensed.

### Qué existe ya en android/

Paquete com.daniviaworld.helios, minSdk 24, targetSdk y compileSdk 34,
versión 0.3.0 (versionCode 3). Jetpack Compose (BOM 2024.06.00, Material
3), Coil para imágenes y Firebase BoM 33.1.2 con auth y firestore. 13
archivos de Kotlin, unas 1.700 líneas:

  -----------------------------------------------------------------------
  Archivo                           Para qué sirve
  --------------------------------- -------------------------------------
  MainActivity, HeliosApp, Theme,   Arranque, navegación, tema y
  Common                            componentes compartidos.

  Data.kt                           Catalog carga catalog/main y
                                    points/season. LeagueStore escucha
                                    members, market/state, bids/{uid} y
                                    news (por ts descendente, límite 120,
                                    filtrando por to); guarda pujas en
                                    bids/{uid} y bidpub/{uid};
                                    parseMember y parseMarket.

  LoginScreen, LeaguesScreen,       Entrada, mis ligas y contenedor de la
  LeagueScreen                      liga.

  StandingsScreen, TeamScreen,      Clasificación, equipo, mercado con
  MarketScreen, ActivityScreen      pujas y actividad.

  Updater                           Consulta releases/latest de
                                    daniviaworld/HeliosFantasy, descarga
                                    el .apk de la release y lo instala.
  -----------------------------------------------------------------------

Las fuentes (body_400, 500, 600, 700, cond_700_italic y cond_800_italic,
en res/font) ya están incluidas. Falta la dependencia de Firebase
Functions (para runDeals) y la de mensajería (FCM).

### Qué falta por portar

  -------------------------------------------------------------------------
  Función de la   Qué lee o escribe         Observación
  web                                       
  --------------- ------------------------- -------------------------------
  Puntos de la    Lee points/season,        El cálculo del equipo está en
  jornada y en    points/live, rounds/{r},  teamPts y teamPtsReal de
  directo         rounds/a{r} y el once de  index.html; rounds-lib.mjs es
                  members                   la versión de referencia en el
                                            servidor.

  Alineación      Escribe el documento      Formación, once, banquillo
                  completo de members/{uid} (bo), capitán y entrenador;
                                            arrastrar y soltar.

  Ofertas,        Crea deals/{id} con       Los tipos usados son clause,
  intercambios,   status:\'pending\' y      offer, swap y loan.
  cesiones y      llama a runDeals; para    
  clausulazos     aceptar, update de        
                  status:\'accepted\' y     
                  otra llamada              

  Cláusula y      Modifica pm y shAt del    Con confirmación previa.
  blindaje        propio mánager            

  Poner en venta  selling y listings        Con el tope del 125 %.

  Copa, Champions Solo lee rules.copa,      **Toda su lógica está solo en
  y marcador      rules.cl, members y       index.html** (copaBracket,
  flotante        points                    myCup, myCl, cplTies). No hay
                                            copia en el servidor, así que
                                            es lo más arriesgado de portar.

  Pestaña         Lee clausulazos           Resumen por semanas.
  Clausulazos                               

  Actividad y     news, announce,           La cinta advBanner aparece en
  avisos de       catalog/fixtures          Actividad y Alineación.
  adelantados                               

  Favoritos y     pf, pfT y pushSubs        La web usa Web Push; en Android
  push                                      hay que usar FCM (ver abajo).

  Ajustes del     Escribe                   Incluye el borrado y el
  admin           leagues/{id}.rules        deshacer fichajes.

  Perfil          ph, fav, tema claro u     La tarjeta se colorea con el
                  oscuro, insignias de      equipo favorito.
                  fundador y de campeón     
  -------------------------------------------------------------------------

### Puntos delicados

1.  **No romper la web.** Android y la web escriben los mismos
    documentos. Solo se pueden añadir campos opcionales; nunca renombrar
    ni quitar ninguno.

2.  **members/{uid} se escribe entero.** La web usa set sin merge, de
    modo que un cliente nuevo que olvide un campo lo borra. Hay que
    replicar payload() y applyMember() de index.html campo por campo y
    con v:2.

3.  **Carreras con el servidor.** El servidor actualiza el mismo
    documento (primas, puntos, traspasos) y sube rev. La web solo acepta
    versiones con rev mayor que la suya; Android debe hacer lo mismo y
    no guardar con datos antiguos, o pisará dinero cobrado.

4.  **Ids.** Siempre a (id de API-Football), nunca índices del catálogo.

5.  **Dinero.** Se guarda en millones con 2 decimales y se muestra en
    euros enteros (800.000 €).

6.  **Horas.** La semana de clausulazos va de lunes a domingo en hora de
    Madrid; el cierre del mercado y el bloqueo previo a la jornada salen
    de datos del servidor (market/state.end, catalog/fixtures). La app
    solo los muestra.

7.  **Notificaciones push (hecho en la app 0.6.4).** push.js envía por
    Web Push (VAPID) a `pushSubs/{uid}.subs` y por FCM a
    `pushSubs/{uid}.fcm{clave:{t,at,dev}}` (tokens de la app Android,
    máximo 6). saveSub acepta `{fcm, dev}` y `{fcmOff}` y conserva el
    resto de campos del documento. La app usa el canal «helios», el
    icono ic_stat_helios y Push.kt (interruptor en Mi perfil, permiso de
    Android 13, aviso de prueba). Callables nuevos: `supPing({id})`
    (el mánager acaba de escribir a soporte → aviso a los admins/*; marca
    `pg`) y `supReplied({id})` (el admin contesta en admin.html → aviso
    al mánager; marca `rpg`). La app usa el appId web de Firebase (sin
    google-services.json); si FCM fallase con él, registrar una app
    Android en la consola y poner su appId en HeliosApp.kt.
    El paquete de Functions NUNCA debe llevar vapid.json (clave privada).

8.  **Reglas de Firestore.** Revisarlas antes de abrir la app a más
    gente: la economía sigue siendo cliente-confiada.

9.  **Firma y actualizaciones.** android.yml compila y firma con los
    secretos KEYSTORE_B64, KEYSTORE_PASSWORD, KEY_ALIAS y KEY_PASSWORD.
    Hay que usar siempre la misma clave y subir versionCode en cada
    versión; si no, Android no deja actualizar. Cada versión sale como
    release con la etiqueta app-v{versión} y un .apk.

10. **Diseño.** Reproducir tarjetas, césped, pestañas inferiores y
    colores de la web. Los ficheros de referencia son el CSS de
    index.html y las fuentes ya incluidas.

### Orden de trabajo recomendado

1.  Solo lectura: Puntos, Clasificación, Actividad, avisos y marcador
    flotante. No puede dañar datos.

2.  Alineación con escritura de members, comprobando que el total
    coincide con la web con la misma liga.

3.  Mercado completo: pujas, venta, ofertas del dueño y de la liga.

4.  Clausulazos, blindaje, intercambios y cesiones (runDeals).

5.  Copa y Champions, con sus tablas de eliminatoria y grupos.

6.  Push con FCM y favoritos.

7.  Ajustes del admin y perfil.

En cada etapa: compilar con android.yml, instalar, comparar pantalla a
pantalla con la web y no avanzar hasta que coincidan.

## Campos por tema (dic 2026, app 0.7.3)
- Web: `data-pitch` en `<html>` (CSS entre `/*PITCH-START*/` y `/*PITCH-END*/`; capa de adornos `<i class="pdeco">` dentro de cada `.pitch`). Preferencia local `helios.pitch` ("auto" = el del tema).
- App: `Pitch.kt` (mismo dibujo), `Th.pitch`, `PITCHES` y `PK_SKIN` en `Theme.kt`; selector «Campo» en el perfil.
- Helios = «Clásico» (el césped de siempre, sin cambios). Estadio, Retro→Pizarra, Neón, Copa, Mi equipo, Minimal→Plano, y temas nuevos Holograma e Invierno. «Sol de Helios» se elige a mano.
- Solo es aspecto: no toca Firestore.
- 8-12-2026 (app 0.9.5): 10 campos nuevos que solo se eligen a mano (no son de ningún tema): rombos «Corte en rombos», atardecer, lluvia «Bajo la lluvia» (lluvia animada), galaxia (estrellas que titilan), gala «Gala negro y oro» (mármol y destello), playa «Fútbol playa» (olas), pixel «Píxel retro», roja «La Roja ★★» (franja de la bandera y dos estrellas que laten), punk y cuantico «Cuántico» (átomo que cambia de color). Web: CSS `:root:root:root[data-pitch="k"] .pitch` + `.pdeco`; app: ramas nuevas en `Pitch.kt` (turf/decoUnder/lines/outerGlow, `newMotion` para las animadas, `PitchSwatch`). Las animaciones respetan «reducir movimiento» (web) y `Fx.on` (app).

## «Tú» en la clasificación (8-12-2026, app 0.9.6)
- Tu fila lleva marco metálico cian con brillo y destello (web `.prow.me:not(.fnd)`, app `fndFrame(me = true)` + `MeAv`), aro cian en tu escudo y bola cian con tu puesto. Si eres el fundador se queda solo el marco de oro (sin nada cian: decisión del fundador).
- App: la etiqueta «Fundador» ya no se parte en dos líneas y las cifras largas de «Valor» bajan a 20 sp.

## Jugadores desde Biwenger (7-12-2026, app 0.7.6)
API-Football suspendió la cuenta (nov-2026). El catálogo pasa a salir de Biwenger (`cf.biwenger.com/api/v2/competitions/la-liga/data`, sin clave), con `scripts/sync-biwenger.mjs` y el workflow «Sincronizar jugadores» (solo a mano; casilla «prueba» marcada por defecto = no guarda nada y deja `biwenger-preview.json` como artefacto).
- Biwenger trae los 20 equipos, ~535 jugadores y los 20 entrenadores (posición 5), con dorsal, posición, estado, precio Biwenger y `fantasyPrice` (precio LaLiga Fantasy) de todos. Fotos: `https://cdn.biwenger.com/i/p/{id}.png` (también entrenadores); escudos `i/t/{id}.png`. Las fotos de API-Football (`media.api-sports.io`) siguen funcionando sin clave.
- Nadie cambia de id. Emparejamiento: por `b` guardado → nombre exacto en su equipo → palabras → «casi» (apellido con prefijo o una letra de diferencia, misma inicial) → emparejador de resultados contra los libres. Se aceptan solo coincidencias únicas. Alias a mano en `scripts/biwenger-alias.json` ("Nombre Biwenger|COD": "Nombre en el juego" o "nuevo").
- Campo opcional nuevo en cada jugador del catálogo: `b` = id de Biwenger.
- Nuevos: `a = 10.000.000 + id Biwenger` (entrenadores `-(10.000.000 + id)`), precio inicial Transfermarkt o por posición. Web y app usan la foto de Biwenger cuando |a| ≥ 10.000.000 (`pimgUrl`).
- Los que no están en Biwenger → `x: 1` («No disponible»). Precios y posiciones de los que ya estaban NO se tocan (el informe lista las posiciones distintas para cuando se toque la economía).
- Se quitó la ejecución automática de los lunes: con la cuenta suspendida, `sync-players.mjs` caía en «modo solo precios» y reescribía el catálogo.

### Plan B si Biwenger falla: ESPN (anotado 7-12-2026)
Sonda `scripts/probe-planb.mjs` (workflow «Sonda plan B»), desde GitHub Actions:
- **ESPN funciona** sin clave: `site.api.espn.com/apis/site/v2/sports/soccer/esp.1/teams/{id}/roster` da la plantilla completa con dorsal (`jersey`) y posición. Ya dependemos de ESPN para resultados y lesiones. No trae precios Fantasy y muchas fotos faltan (se seguirían usando las que hay).
- football-data.org: necesita clave gratuita (registro). Opción 3.
- SofaScore (403), FotMob (404) y la API antigua de LaLiga Fantasy (404): no sirven.
- Fantasy/Comunio/Biwenger usan datos de Opta (Stats Perform), vía SofaScore en Comunio/Biwenger: proveedor profesional de pago, fuera de alcance.
Idea pendiente: que la sincronización use ESPN automáticamente si Biwenger falla, con las mismas protecciones (sin cambiar ids, sin borrar a nadie).

## Puntuación tipo LaLiga Fantasy: HECHA el 7-12-2026 (app 0.8.0), cuenta desde la J16

- results-lib.mjs: V3_FROM = 16, FANTASY (tabla), fantasyRows (desglose), loadCore (lee la API "core" de ESPN:
  events/{ev}/competitions/{ev}/competitors/{team}/roster → statistics.$ref de cada jugador), fantasyExtra y nota del partido
  (DAZN_BASE por posición + DAZN_W × estadísticas, cortes DAZN_CUTS = [6,2 6,6 7,0 7,8] → 0..4; ajustada con 547 notas de
  SofaScore de las J14-J15, error medio 0,27). La nota usa la posición del catálogo (setDazn en finalizePoints/resolveUnmatched).
- Si un partido de la J16 o posterior no tiene las estadísticas de los titulares, results.mjs no lo puntúa y lo reintenta.
- statArr de esas jornadas: [12] = 3 marca la fila; [13] ocasiones, [14] balones al área, [15] penaltis provocados (de la
  narración: "X draws a foul in the penalty area"), [16] cometidos, [17] parados, [18] paradas, [19] despejes, [20] segundas
  amarillas, [21] tiros a puerta, [22] regates, [23] recuperaciones (ballRecovery + interceptions), [24] posesiones perdidas
  (pases fallados + balones perdidos + regates fallados), [25] nota 0..4; [11] = goles encajados con el jugador en el campo.
  addStat/addArr: 8, 11 y 12 con máximo. Web (fanRowsOf) y app (fanRowsOf en Market.kt, FantasyTest) suman igual que el servidor.
- live-run.mjs (solo en el paquete de Functions) lee las estadísticas detalladas como mucho cada 4 minutos por partido.
- Prueba de solo lectura: workflow «Prueba puntuación Fantasy» (scripts/test-fantasy-jornada.mjs, RONDA=15).
- J15 recalculada: Oblak −2 y Lejeune 10 iguales que Fantasy; Danjuma y Raphinha difieren por la posición del catálogo.
- Hay que redesplegar las Functions (paquete helios-functions-0.8.0) ANTES del 11-12 (primer partido de la J16).
- Economía HECHA el 7-12-2026 (app 0.8.2, Functions 0.8.2):
  · Prima por punto 0,1 → 0,05 M en Helios 2.0 y HISPANIA DWT (scripts/set-prima.mjs, con noticia en cada liga).
    10-12-2026: el usuario la volvió a poner a mano en 0,1 M en las dos ligas y quiere dejarla así (60 puntos = 6 M). NO volver a cambiarla.
  · Tramos de valor desde la J16 (market-lib pointFactor(pts, r)): 19+ +10 %, 12-18 +6 %, 8-11 +3 %, 3-7 0, −2..2 −3 %,
    −3 o menos −6 %. Hasta la J15, los antiguos.
  · Precio de Fantasy (Biwenger fantasyPrice) SOLO para jugadores nuevos; los existentes conservan su valor (el usuario
    no quiere revalorizar las plantillas en bloque).
  · 52 posiciones cambiadas a las de Biwenger (sync-players con «posiciones»; copia en catalog/backup-202612072252).
  · Redesplegar Functions 0.8.2 (market-lib nuevo) antes del 11-12.
- Puntos DAZN reales que faltan para afinar los cortes: Pedri, Koundé, Mbappé y Courtois (J15).

### Tanda de penaltis (minijuego) — HECHO el 8-12-2026 (web y app 0.9.3)

-   Juego de chutar penaltis deslizando el dedo: el balón va donde se suelta
    el dedo (mirilla), la potencia sale del tramo más rápido del gesto y la
    curva del gesto solo dobla la trayectoria. Gol 1 punto, escuadra 2; con 3
    fallos se acaba; el portero mejora con cada gol.
-   Motor: `var PKG=(function(){...})()` dentro de index.html. La app usa EL
    MISMO código en un WebView: `android/app/src/main/assets/pk/pk.html`
    (puente `AND` en Pk.kt). Si se toca el motor, copiarlo igual en los dos.
-   Datos: `leagues/{id}/pk/{uid}` = {d:'AAAA-MM-DD' (fecha local), n:
    intentos ese día (máx. 3), h:{'AAAA-MM': mejor puntuación}, ts}. Cada uno
    escribe solo el suyo (regla en firestore.rules: hay que publicarla).
    El intento se apunta al empezar la tanda (salir no lo devuelve).
-   Dónde sale: tarjeta «Rey del penalti · mes» arriba del todo en Récords
    (top 3 + tu puesto + rey del mes anterior) y «⚽ Tanda de penaltis» en el
    menú. Premio: solo el título (sin dinero), así no importan las trampas.
-   App 0.9.4: animación de entrada en el motor (focos, portero, balón al
    punto y título; se salta tocando) y logro «⚽ Rey del penalti» en la Sala
    de trofeos (11.º logro; m.pk = meses ganados, pkWins/Pk.wins). En la app,
    pantalla de carga con balón hasta que el WebView avisa con AND.ready().

### Desglose de jornada (app 0.9.8, 10-12)
- Bug: el "Total jornada" de la ficha (jornadas antiguas, J<16) no sumaba "Puntos Helios" ni "Goles en contra del equipo" (st[9], st[10]). Ahora el total es siempre el guardado (p.jp[j], el de la clasificación).
- Si el desglose no llega a ese total por el cambio de posiciones del 7-12 (87 casos), sale la línea "Ajuste por la posición que tenía esa jornada". No se tocó ningún dato.
- Revisión de solo lectura: workflow "Revisar puntos y desgloses" (scripts/diag-points.mjs).

### Mi fichaje (app 0.9.9, 10-12)
- Botón verde "Mi fichaje" en la ficha de los jugadores PROPIOS (web mfBtn/mfOpen/mfBody; app MiFichaje.kt). Solo lectura: noticias de la liga where a==id y where tr.g==id (intercambios).
- Último fichaje tuyo = última noticia pública con tr.t==tú (o tr.f==tú en swap con g); se anula si después tr.f==tú (venta). Antes del 24-10 no había tr: se usa la privada "Fichas a … por X €/X M".
- Muestra pagado / vale hoy / revalorización, fecha, cómo, días, puntos desde el fichaje (jornadas que empiezan después), coste por punto, cláusula, protección e historial (15 últimos). Sin fichaje → "De tu plantilla inicial".
- App: en la cabecera de la ficha, valores de más de 11 caracteres a 13 sp y "Puntos"/"Media" sin partir.

### J16: la función resultsTick no procesa resultados (11-12)
- Comprobado con los registros: los 10 partidos de la J15 los procesaron ejecuciones de GitHub (casi todas manuales); resultsTick ninguno. Causa probable: la función no tiene FOOTBALL_DATA_KEY (el calendario es src 'fd' y en ese caso se salta). El cron de GitHub "cada 5 min" solo corre unas pocas veces al día.
- Puente: workflow "Resultados en bucle (jornada)" (results-loop.yml + scripts/loop-check.mjs): mismo results.mjs cada 4 min con partidos cerca y cada 30 min si no; tandas de 345 min que se relanzan solas hasta que no quedan partidos en 3 días. Lanzado el 11-12 a las 17:00 para la J16.
- Arreglo definitivo pendiente: poner FOOTBALL_DATA_KEY en functions/.env y redesplegar (desplegar.bat). Después se puede dejar de lanzar el bucle.
- Revisión de solo lectura: workflow "Estado de la jornada" (scripts/diag-j16.mjs).

### Puntos: entrenador y banquillo bajo el campo (app 0.9.10, 13-12)
- Pantalla Puntos (propia y de un rival), como LaLiga Fantasy: debajo del campo, recuadro del entrenador con sus puntos y el banquillo completo (desliza en horizontal; "–" si no jugó esa jornada).
- Cambios automáticos (subsOf, misma regla que rounds-lib subsFor): el suplente que entra lleva la marca verde ENTRA y el titular sustituido, la roja SALE con la carta atenuada; debajo, panel "Cambios automáticos".
- Web: ptsSubs/ptsOutMark/ptsPlayed/ptsExtras (teamPtsReal y viewRival). App: PtsExtras + ptsPlayed (Team.kt), Slot con ptTxt y tag (Cards.kt).
- Solo visual: no cambia el cálculo ni Firestore. El banquillo sale cuando hay foto de la jornada (rounds elig con bn); sin foto, en un rival solo se ve el entrenador.
- 0.9.11 (13-12, a petición del usuario): el banquillo de Puntos muestra SOLO el primer suplente de cada posición (POR/DEF/CEN/DEL, 4 huecos fijos como en Alineación; hueco vacío si no hay), que es el único que puede entrar. Entrenador centrado entre el campo y el banquillo.

### Liga de ligas en directo: arreglo (13-12)
- Síntoma: la Liga de ligas no mostraba la J16 en directo (lstats sin escribir desde el 7-12, live:null).
- Causa: results.mjs (LLIVE) elegía como "jornada en juego" la más antigua con partidos jugados y sin cerrar; las J1 y J6 siguen sin cerrar (algún aplazado), así que salía r=1 y la media en directo quedaba vacía.
- Arreglo (solo results.mjs, no las libs): solo cuentan jornadas POSTERIORES a la última cerrada y sin partidos adelantados. Verificado con diag-ll2 (repite leagueStats con datos reales): Helios 2.0 29,3 y HISPANIA 30,3 en directo.
- Se canceló la tanda del bucle de resultados que llevaba el código viejo y se relanzó (results-loop, prueba=false) a las 18:15 del 13-12.
- OJO al redesplegar las Functions: su copia de results.mjs debe llevar este cambio.
- Revisiones de solo lectura nuevas: diag-ll.yml (lstats, lclash, directo) y diag-ll2.yml (cálculo paso a paso).

### Sin minutos no puntúa + sanciones de Biwenger (16-12, app 0.9.12)
- Caso: Álex Primo (LEV POR, suplente) tenía -3 en la J16 sin jugar: -1 por amarilla en el banquillo y -2 por los 3 goles que encajó su equipo.
- Regla (desde V3_FROM=16, como LaLiga Fantasy): quien no sale al campo no puntúa. results-lib: noPlay(s) y finalizePoints lo salta; resolveUnmatched devuelve pts null. results.mjs guarda igualmente sus estadísticas en points/s{r} (las tarjetas cuentan para sanciones) pero no crea puntos en points/season, así que no cuenta como "jugó" para los cambios automáticos.
- Web (fanFill) y app (Market.kt): estadísticas de Fantasy con 0 minutos y sin puntos → "No ha jugado esta jornada."
- fix-cero.yml/fix-cero.mjs: quita de points/season esos puntos ya guardados (prueba primero; aplicar="si"). En la J16 solo era Primo y ningún mánager lo tenía alineado ni en el banquillo.
- Sanciones: planSuspensions solo ve rojas y 5.ª amarilla en el último partido. Ahora planBwSanctions (results-lib) añade los "sanctioned" de Biwenger que falten como k:'manual' (r = mayor jornada citada en el motivo o el próximo partido; n = motivo), que la web y la app ya muestran. Caso 16-12: J. Giménez (COR), Buonanotte (ELC, J15-17), Reque (LEV, "Requena" en Biwenger). diag-sus.yml compara con Biwenger y dice qué añadiría.
- Cambian results-lib y results.mjs: hay que meterlos en el paquete de las Functions al redesplegar (liveTick usa finalizePoints: hasta entonces, en directo un suplente con tarjeta podría verse con puntos hasta que acabe el partido).

### Precios confundidos corregidos (17-12)
- Baena, Giuliano Simeone, Pablo Barrios, Lee Kang-In, Fortuño y Dituro tenían el precio de otro jugador de Transfermarkt (nombre completo distinto). Se corrigieron con fix-precios.yml (prueba previa y luego aplicar=si): 45 / 38,5 / 31,5 / 28,5 / 24 / 11,5 M en catálogo y en las dos ligas, cláusulas de sus dueños a ×2 (regla de las ligas) y se anularon las pujas por Baena con aviso privado. Saldos sin tocar.
- Los precios quedan fijados por id en scripts/precios-manuales.json para que una nueva sincronización no los vuelva a romper.
- diag-precios.yml compara el catálogo con Biwenger (solo lectura) para encontrar más casos.

### Jugadores sin emparejar resueltos (17-12)
- Alias ESPN→catálogo añadidos en scripts/aliases.json: Chupete→Chupe, Dani Requena→Reque, Youssef Lekhedim→Yusi, Carlos Protesoni→C. Benavídez, Djené→D. Dakonam, Rafa Garrido→Rafita (identificados por dorsal, posición e id de Biwenger). results.yml les acreditó a posteriori los puntos de todas las jornadas (73 registros). Las jornadas ya cerradas de los mánagers no cambian.
- Paquete de Functions 0.8.6 = 0.8.5 + aliases.json nuevo (para puntos en directo).
- Pendientes menores: Óscar González (MAL) no está en el catálogo (lo añadiría sync-players); canteranos sin ficha (Vizcay, Imga, Jan Peries, Juani) y jugadores que se fueron tras J1-J3.

### «No disponible» que sí juegan (19-12)
- La sincronización con Biwenger marca x a quien no está en Biwenger, y Biwenger no tiene a varios canteranos/filiales que juegan con el primer equipo. scripts/disponibles-manuales.json lista los que deben seguir disponibles (sync-biwenger.mjs los respeta). Corregidos con fix-disponibles.yml: El Jmili, Tidiane Thiam, M. Martinez, André Almeida, Aimar Blázquez, Vallecillo, Castellanos, Cala.
- J. Louis-Jean (a=344838, recibe los puntos de ESPN) y «Johaneko» (a=10043171, ficha de Biwenger) eran el mismo jugador: Louis-Jean queda disponible con b=43171 y Johaneko pasa a No disponible (nadie lo tenía). biwenger-alias.json: "Johaneko|BIL": "344838".
- diag-xjuegan.yml (solo lectura) busca más casos: x con minutos o puntos recientes.
