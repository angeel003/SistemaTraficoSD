# Sistema Distribuido de Gestión del Tráfico Urbano (SD)

Trabajo en grupo de Sistemas Distribuidos.

Simulación de un sistema de gestión de tráfico urbano en Java que combina sensores concurrentes por cruce, comunicación mediante datagramas UDP, cálculo de rutas óptimas con álgebra de matrices en el semianillo `(min, +)` y la función BPR, semáforos adaptativos por ocupación y un panel web en Tomcat 9.

## Repositorio y memoria

- Repositorio en GitHub: https://github.com/angeel003/SistemaTraficoSD
- Proyecto en Overleaf: https://www.overleaf.com/project/6b1142beac782539e2b6c717

---

## Estructura del proyecto

```text
SistemaTraficoSD/
├── src/
│   ├── CamaraCruce.java        # Hilo sensor UDP por cruce (conteo cada 1500 ms)
│   ├── LanzadorCamaras.java    # Configuración de red, mapa TRAMOS_CIUDAD y consola
│   ├── ReceptorUDP.java        # Hilo servidor UDP que escucha paquetes y actualiza el grafo
│   ├── Trafico.java            # Matriz de adyacencia, BPR, rutas (min,+) y semáforos
│   ├── MatrizUtil.java         # Potencias matriciales en (+,×) y (min,+)
│   ├── Ruta.java               # Representación de una ruta óptima y su coste en segundos
│   ├── Coche.java              # Vehículo con tramo actual y cruce destino
│   ├── SimulacionTrafico.java  # Simulación de 30 vehículos, semáforos y atascos
│   └── PruebaRutas.java        # Pruebas independientes de M^k, BPR y rutas mínimas
├── web/
│   ├── src/TraficoServlet.java # Panel web visual con mapa SVG y controles (Tomcat 9)
│   ├── WEB-INF/web.xml         # Descriptor Servlet 4.0 (/panel)
│   ├── compilar_y_desplegar.bat
│   ├── INICIAR_TOMCAT.bat
│   └── DETENER_TOMCAT.bat
├── memoria completa/
│   ├── main.tex                # Memoria completa en LaTeX (con Pruebas de ejecución)
│   ├── Portada.jpg             # Portada y figuras del marco teórico (Grafo_ejemplo.png, grafica1.png)
│   └── captura_*.png           # Capturas de ejecución en consola y panel web
├── presentacion/
│   └── Grabación 2026-12-11 172456.mp4 # Vídeo de demostración del sistema
└── INICIAR_WEB.bat             # Acceso directo en raíz para iniciar Tomcat 9 y abrir el panel
```

---

## Módulos y clases

### 1. Cámaras, concurrencia y comunicación UDP
- **`CamaraCruce.java`**: implementa `Runnable` para vigilar un cruce concreto (`C1`–`C6`). Cada `1500 ms` cuenta cuántos vehículos hay en cada tramo entrante dentro de un bloque `synchronized (coches)` (evitando condiciones de carrera mientras la simulación mueve coches) y envía un paquete por `DatagramSocket`. Puede detenerse de forma segura mediante `detener()` usando una bandera `volatile`.
- **`LanzadorCamaras.java`**: punto de entrada por consola (`main`). Define `HOST_SERVIDOR = "localhost"`, `PUERTO_UDP = 5000` y el mapa `TRAMOS_CIUDAD`, instancia `SimulacionTrafico`, lanza el hilo periódico de tráfico (`moverCoches()` cada `1500 ms`), arranca los 6 hilos `CamaraCruce` y gestiona los comandos interactivos desde teclado (`Scanner`).
- **`ReceptorUDP.java`**: hilo receptor (`Runnable`) ejecutado como *daemon* desde `SimulacionTrafico`. Escucha datagramas en `DatagramSocket(puerto)` con un buffer de `2048` bytes y pasa cada mensaje recibido a `trafico.actualizar(...)`.
- **Protocolo UDP**: texto plano con el formato:
  ```text
  CAMARA;<idCruce>;<tramo1>:<coches1>;<tramo2>:<coches2>[;<tramo3>:<coches3>]
  ```
  Ejemplo: `CAMARA;C3;C2-C3:8;Ext3-C3:2` (o 3 tramos en `C5`).

### 2. Grafo de tráfico, cálculo de rutas y semáforos
- **`Trafico.java`**: construye las matrices del grafo dirigido a partir de `TRAMOS_CIUDAD` (`validos`, `coches`, `espera`, `tiempo`) y procesa las lecturas UDP en `actualizar(String)`.
  - **Modelo de congestión (BPR)**: recalcula el tiempo de cada tramo con `t = t0 * (1 + alfa * (q / C)^beta)`, usando `TIEMPO_BASE = 10.0` s, `CAPACIDAD = 12` coches, `ALFA = 1.0` y `BETA = 2.0`.
  - **Rutas óptimas y atascos**: `rutaMasRapida(origen, destino, atascados)` aplica `PENALIZACION_ATASCO = 1000.0` s sobre los cruces atascados y calcula `W^(n-1)` en el semianillo `(min, +)` reconstruyendo nodos y tramos; `numeroCaminos(origen, destino, k)` calcula `(M^k)_{s,t}`.
  - **Semáforos adaptativos**: `elegirVerde(String[] entrantes)` abre en cada cruce la calle entrante con mayor prioridad (`coches + espera`), reinicia su contador `espera` a `0` e incrementa en `1` la espera de las calles con vehículos que permanecen en rojo (`getEspera(tramo)`).
- **`MatrizUtil.java`**: utilidades matriciales del marco teórico:
  - `potenciaCaminos(m, k)`: potencia $M^k$ en `(+, ×)` para contar caminos de longitud $k$.
  - `potenciaMinPlus(w, k)` y `potenciaMinPlusConCamino(w, k, siguiente)`: potencia $W^{\otimes k}$ en `(min, +)` guardando el primer salto óptimo en `siguiente`.
- **`Ruta.java`**: encapsula `nodos`, `tramos` y `coste` en segundos, con `siguienteTramo()` y `toString()`.

### 3. Simulación de vehículos y pruebas
- **`Coche.java`**: representa cada vehículo con `tramoActual` (modificable con `setTramoActual`) y su cruce `destino` final.
- **`SimulacionTrafico.java`**: crea `NUM_COCHES = 30` en los accesos exteriores (`Ext*`) con destino alcanzable (`crearCoche()`), arranca `ReceptorUDP` cuando `USAR_UDP = true` y coordina el avance por turnos en `moverCoches()` dentro de `synchronized (coches)`:
  - En cada tick actualiza los semáforos (`TURNOS_VERDE = 1`), dejando cruzar hasta `COCHES_POR_TURNO = 5` coches por calle en verde respetando orden de llegada y el límite `CAPACIDAD_TRAMO = 12`.
  - Permite bloquear/desbloquear cruces (`cambiarAtasco(cruce)`) y consultar el estado completo por consola (`getResumen()`).
- **`PruebaRutas.java`**: `main` independiente para verificar `M^1..M^6[C1][C3]` y los cambios de ruta en `(min, +)` al saturar tramos (`C1-C2`, `C1-C5`) o bloquear `C2`.

### 4. Panel web con Servlet en Tomcat 9 (`web/`)
Se ubica en `web/` (separado de `src/`) para que la compilación estándar por consola con `javac src\*.java` no dependa de `servlet-api.jar`:
- **`web/src/TraficoServlet.java`**: extiende `HttpServlet` (`init`, `doGet`, `doPost`, `destroy`). Reutiliza directamente `SimulacionTrafico`, `CamaraCruce` y `LanzadorCamaras` sin duplicar lógica, añadiendo interpolación visual continua de los vehículos, un endpoint JSON (`?estado=1`) y un mapa SVG interactivo en el navegador para cambiar entre modo automático (`12` coches) y manual (`0` coches), ajustar velocidad (`1,5 s` / `0,8 s`), lanzar vehículos desde `Ext1`–`Ext5` y atascar cruces `C1`–`C6`.
- **`web/WEB-INF/web.xml`**: mapea `TraficoServlet` en `/panel`.
- **`web/compilar_y_desplegar.bat`, `web/INICIAR_TOMCAT.bat` y `web/DETENER_TOMCAT.bat`**: compilan con `servlet-api.jar`, despliegan en Tomcat 9 y gestionan su arranque/parada.

---

## Red viaria (`TRAMOS_CIUDAD`)

El grafo dirigido cuenta con **6 cruces** (`C1`–`C6`) y **5 accesos exteriores de entrada** (`Ext1`–`Ext5`):

- **`C1`**: `Ext1-C1`, `Ext2-C1`
- **`C2`**: `C1-C2`, `C5-C2`
- **`C3`**: `C2-C3`, `Ext3-C3`
- **`C4`**: `Ext4-C4`, `C1-C4`
- **`C5`**: `C1-C5`, `C6-C5`, `C4-C5` *(cruce de 3 entradas)*
- **`C6`**: `Ext5-C6`, `C3-C6`

---

## Requisitos y ejecución

> **IMPORTANTE — Requisitos para ejecutar sin problemas:**
> - **Java 9 o superior** (JDK 11, 17, 21, 27...): **no compila en Java 8** por el uso de `List.of` y `Set.of` en `Trafico.java` y `PruebaRutas.java`.
> - **Apache Tomcat 9** *(no Tomcat 10/11)* para el panel web: `TraficoServlet.java` utiliza la API `javax.servlet.*` (Servlet 4.0; a partir de Tomcat 10 cambió a `jakarta.servlet.*`).
> - **Scripts `.bat` en Windows y alternativa manual (Linux/Mac):** los `.bat` de `web/` detectan automáticamente `%CATALINA_HOME%` (o `..\..\Herramientas\tomcat9`) y el JDK instalado en el sistema. En Linux/Mac o si se prefiere despliegue manual, se compila con `servlet-api.jar` y se copia `web/WEB-INF/web.xml` al directorio `TraficoSD/WEB-INF/` de Tomcat 9.
> - **Puertos libres (`5000` UDP y `8080` HTTP):** no ejecutes `LanzadorCamaras` por consola al mismo tiempo que Tomcat 9, ya que ambos escuchan en el puerto UDP `5000`.

### Ejecución por consola
```powershell
mkdir bin -Force
javac -encoding UTF-8 -d bin src\*.java
java -cp bin LanzadorCamaras
```
Comandos disponibles en consola:
- `RESUMEN`: muestra coches reales vs. recibidos por UDP, bonus de espera y estado del semáforo (`VERDE` / `rojo`) por tramo.
- `C1`..`C6`: atasca o desatasca el cruce indicado.
- `SALIR`: detiene los hilos de las cámaras y cierra el programa.

Para ejecutar solo las pruebas matemáticas y de rutas:
```powershell
java -cp bin PruebaRutas
```

### Ejecución del panel web (Tomcat 9)
1. En Windows, ejecuta **`INICIAR_WEB.bat`** en la raíz del proyecto (o `web\INICIAR_TOMCAT.bat`): compila, despliega en Tomcat 9 y abre el navegador automáticamente.
2. Accede a `http://localhost:8080/TraficoSD/panel`.
3. Al finalizar, ejecuta `web\DETENER_TOMCAT.bat` para detener el servidor y liberar los puertos `8080` y `5000`.

Despliegue manual en Linux/Mac (o sin usar `.bat`):
```bash
mkdir -p "$CATALINA_HOME/webapps/TraficoSD/WEB-INF/classes"
cp web/WEB-INF/web.xml "$CATALINA_HOME/webapps/TraficoSD/WEB-INF/web.xml"
javac -encoding UTF-8 -cp "$CATALINA_HOME/lib/servlet-api.jar" -d "$CATALINA_HOME/webapps/TraficoSD/WEB-INF/classes" src/*.java web/src/TraficoServlet.java
"$CATALINA_HOME/bin/startup.sh"
```
