import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

public class SimulacionTrafico {
    static final int NUM_COCHES = 30;
    static final int CAPACIDAD_TRAMO = 12;
    static final boolean USAR_UDP = true;

    private final List<Coche> coches = new ArrayList<>();
    private final Trafico trafico;
    private final Random azar = new Random();
    private final Set<String> atascados = ConcurrentHashMap.newKeySet();
    private final List<String> entradas = new ArrayList<>();

    public SimulacionTrafico() {
        trafico = new Trafico(LanzadorCamaras.TRAMOS_CIUDAD);

        for (String[] cruce : LanzadorCamaras.TRAMOS_CIUDAD)
            for (String tramo : cruce)
                if (tramo.startsWith("Ext")) entradas.add(tramo);

        synchronized (coches) {
            for (int i = 0; i < NUM_COCHES; i++) coches.add(crearCoche());
            actualizarEstadoDirecto();
        }

        if (USAR_UDP) {
            Thread hilo = new Thread(new ReceptorUDP(trafico, LanzadorCamaras.PUERTO_UDP));
            hilo.setDaemon(true);
            hilo.start();
        }
    }

    public List<Coche> getCoches() { return coches; }

    private Coche crearCoche() {
        String tramo = entradas.get(azar.nextInt(entradas.size()));
        String cruce = tramo.substring(tramo.indexOf('-') + 1);
        String destino;
        int intentos = 0;
        do {
            destino = "C" + (1 + azar.nextInt(6));
        } while ((destino.equals(cruce) || trafico.rutaMasRapida(cruce, destino, atascados) == null)
                 && ++intentos < 10);
        return new Coche(tramo, destino);
    }

    private int contar(String tramo) {
        int c = 0;
        for (Coche co : coches) if (co.getTramoActual().equals(tramo)) c++;
        return c;
    }

    private void actualizarEstadoDirecto() {
        for (String[] cruce : LanzadorCamaras.TRAMOS_CIUDAD)
            for (String tramo : cruce)
                trafico.setCoches(tramo, contar(tramo));
    }

    public void moverCoches() {
        synchronized (coches) {
            if (!USAR_UDP) actualizarEstadoDirecto();

            for (int i = 0; i < coches.size(); i++) {
                Coche c = coches.get(i);
                String cruce = c.getTramoActual().substring(c.getTramoActual().indexOf('-') + 1);
                if (atascados.contains(cruce)) continue;
                if (cruce.equals(c.getDestino())) { coches.set(i, crearCoche()); continue; }
                Ruta ruta = trafico.rutaMasRapida(cruce, c.getDestino(), atascados);
                if (ruta == null) continue;
                String sig = ruta.siguienteTramo();
                if (sig != null && contar(sig) < CAPACIDAD_TRAMO) c.setTramoActual(sig);
            }
        }
    }

    public void cambiarAtasco(String cruce) {
        if (!cruce.matches("C[1-6]")) {
        System.out.println("Cruce no valido: " + cruce + " (usa C1..C6)");
        return;
    }
        if (atascados.contains(cruce)) {
            atascados.remove(cruce);
            System.out.println("Cruce " + cruce + " desatascado");
        } else {
            atascados.add(cruce);
            System.out.println("Cruce " + cruce + " ATASCADO (desviando trafico)");
        }
    }

    public String getResumen() {
        StringBuilder sb = new StringBuilder("\n--- ESTADO DEL TRAFICO ---\n");
        synchronized (coches) {
            for (String[] cruce : LanzadorCamaras.TRAMOS_CIUDAD)
                for (String tramo : cruce)
                    sb.append(String.format("%-10s -> Reales: %2d | UDP: %2d%n",
                            tramo, contar(tramo), trafico.getCoches(tramo)));
            sb.append("Cruces atascados: ").append(atascados).append("\n");
            sb.append("--- MARCO TEORICO (M^k) ---\n");
            sb.append("Caminos C1->C6 (M^3): ")
              .append(trafico.numeroCaminos("C1", "C6", 3)).append("\n");
            sb.append("Caminos C1->C6 (M^4): ")
              .append(trafico.numeroCaminos("C1", "C6", 4)).append("\n");
            Ruta r = trafico.rutaMasRapida("C1", "C6", atascados);
            sb.append("Ruta actual C1->C6: ")
              .append(r != null ? r : "Sin ruta").append("\n");
        }
        return sb.toString();
    }
}
