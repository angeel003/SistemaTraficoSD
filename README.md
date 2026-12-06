# Sistema de Gestion del Trafico Urbano (SD)

Trabajo en grupo de Sistemas Distribuidos.

Simulacion de sensores de trafico en distintos cruces y servicios para agregar datos, detectar congestiones y proponer rutas alternativas en Java.

## Memoria

- Proyecto en Overleaf: https://www.overleaf.com/project/6b1142beac782539e2b6c717

---

## Parte de Ángel - Sistema de Cámaras en Cruces

Clases incluidas en `src/`:
- `CamaraCruce.java`: hilo (`Runnable`) que vigila un cruce, cuenta cuántos coches hay en cada tramo entrante usando `synchronized(coches)` y envía los datos por UDP.
- `LanzadorCamaras.java`: define la configuración de red, el mapa de tramos (`TRAMOS_CIUDAD`), arranca la simulación de tráfico y lanza los 6 hilos de cámaras (`C1..C6`) junto con el menú por consola.

### Apuntes de conexión con el resto del proyecto

1. **Sincronización con la simulación de coches:**
   - `CamaraCruce` recibe la lista compartida `List<Coche>` de `SimulacionTrafico`.
   - Tanto las cámaras al contar (`getTramoActual()`) como la simulación al mover vehículos usan `synchronized(coches)` sobre esa lista compartida para evitar errores de concurrencia.

2. **Envío UDP hacia el receptor de tráfico (`ReceptorUDP`):**
   - Host y puerto configurables en `LanzadorCamaras.java`: `HOST_SERVIDOR = "localhost"`, `PUERTO_UDP = 5000`.
   - Frecuencia: cada cámara envía 1 paquete cada `1500 ms`.
   - Formato del mensaje:
     ```text
     CAMARA;<cruce>;<tramo1>:<coches1>;<tramo2>:<coches2>[;<tramo3>:<coches3>]
     ```
     Ejemplo: `"CAMARA;C3;C2-C3:8;Ext3-C3:2"` (o 3 tramos en `C5`).

3. **Mapa de tramos (`TRAMOS_CIUDAD` en `LanzadorCamaras.java`):**
   - Cruces `C1..C6` (`C5` tiene 3 entradas; el resto 2) y accesos exteriores numerados `Ext1..Ext5`. Si cambiamos cruces o calles solo hay que editar ese array.
