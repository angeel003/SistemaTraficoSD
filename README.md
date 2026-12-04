# Sistema de Gestion del Trafico Urbano (SD)

Trabajo en grupo de Sistemas Distribuidos.

Simulacion de sensores de trafico en distintos cruces y servicios para agregar datos, detectar congestiones y proponer rutas alternativas en Java.

## Memoria

- Proyecto en Overleaf: https://www.overleaf.com/project/6b1142beac782539e2b6c717

---

## Parte de Ángel - Sistema de Cámaras en Cruces

De momento he subido las dos clases de mi parte dentro de `src/`:
- `CamaraCruce.java`: hilo (`Runnable`) que vigila un cruce, cuenta cuántos coches hay en cada tramo entrante usando `synchronized(coches)` y envía los datos por UDP.
- `LanzadorCamaras.java`: define la configuración de red, el mapa de tramos (`TRAMOS_CIUDAD`) y arranca los 6 hilos de cámaras (`C1..C6`).

### Apuntes de conexión con el resto del proyecto

1. **Conexión con la simulación de coches:**
   - `CamaraCruce` recibe la lista compartida `List<Coche>`.
   - La clase `Coche` necesita tener `getTramoActual()` devolviendo el nombre del tramo (ej. `"C2-C3"`).
   - Al mover, añadir o quitar coches de la lista compartida hay que usar `synchronized(coches)` para evitar errores al contar desde los hilos.
   - En `LanzadorCamaras.java` se sustituirá `SimulacionTrafico` (referencia temporal) por la clase real que mueva los coches y devuelva la `List<Coche>`. *(Nota: `Coche` y esa clase de simulación aún faltan por añadir en `src/` cuando esté lista la parte de coches).*

2. **Envío UDP hacia el gestor de semáforos / servidor:**
   - Host y puerto configurables en `LanzadorCamaras.java`: `HOST_SERVIDOR = "localhost"`, `PUERTO_UDP = 5000`.
   - Frecuencia: cada cámara envía 1 paquete cada `1500 ms`.
   - Formato exacto del mensaje:
     ```text
     CAMARA;<cruce>;<tramo1>:<coches1>;<tramo2>:<coches2>[;<tramo3>:<coches3>]
     ```
     Ejemplo: `"CAMARA;C3;C2-C3:8;Ext3-C3:2"` (o 3 tramos en `C5`).
   - Para leerlo en el receptor:
     ```java
     String[] partes = recibido.trim().split(";");
     String cruce = partes[1]; // ej: "C3"
     for (int i = 2; i < partes.length; i++) {
         String[] dato = partes[i].split(":");
         String tramo = dato[0];
         int coches = Integer.parseInt(dato[1]);
     }
     ```

3. **Mapa de tramos (`TRAMOS_CIUDAD` en `LanzadorCamaras.java`):**
   - Cruces `C1..C6` (`C5` tiene 3 entradas; el resto 2) y accesos exteriores numerados `Ext1..Ext5`. Si cambiamos cruces o calles solo hay que editar ese array.
