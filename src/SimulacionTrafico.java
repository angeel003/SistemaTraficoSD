import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

public class SimulacionTrafico {
    static final int NUM_COCHES = 30;
    static final int CAPACIDAD_TRAMO = 12;
    static final boolean USAR_UDP = true;
    static final int TURNOS_VERDE = 1;     //Tiempo fijo de cada verde (1 turnos de 1,5 s)
    static final int COCHES_POR_TURNO = 5; //Coches que pueden cruzar un semáforo en cada turno

    private final Set<String> verdes = new HashSet<>(); //Tramos que tienen ahora el semáforo en verde
    private int turno = 0;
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
        //Solo elegimos entre los destinos a los que de verdad se puede llegar
        List<String> posibles = new ArrayList<>();
        for (int i = 1; i <= 6; i++) {
            String d = "C" + i;
            if (!d.equals(cruce) && trafico.rutaMasRapida(cruce, d, atascados) != null) posibles.add(d);
        }
        return new Coche(tramo, posibles.get(azar.nextInt(posibles.size())));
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

    //Un semáforo en verde por cruce, elegido con los datos de las cámaras
    private void cambiarSemaforos() {
        verdes.clear();
        for (String[] entrantes : LanzadorCamaras.TRAMOS_CIUDAD) {
            String verde = trafico.elegirVerde(entrantes);
            if (verde != null) verdes.add(verde);
        }
    }

    public void moverCoches() {
        synchronized (coches) {
            if (!USAR_UDP) actualizarEstadoDirecto();
            if (turno++ % TURNOS_VERDE == 0) cambiarSemaforos();

            Map<String, Integer> cruzados = new HashMap<>(); //Coches que han salido de cada tramo en este turno
            List<Coche> movidos = new ArrayList<>();
            for (int i = 0; i < coches.size(); i++) {
                Coche c = coches.get(i);
                String actual = c.getTramoActual();
                //Si está en rojo o ya han pasado demasiados, el coche espera
                if (!verdes.contains(actual) || cruzados.getOrDefault(actual, 0) >= COCHES_POR_TURNO) continue;
                String cruce = actual.substring(actual.indexOf('-') + 1);
                if (atascados.contains(cruce)) continue;
                if (cruce.equals(c.getDestino())) {
                    coches.set(i, crearCoche());
                } else {
                    Ruta ruta = trafico.rutaMasRapida(cruce, c.getDestino(), atascados);
                    if (ruta == null) continue;
                    String sig = ruta.siguienteTramo();
                    if (sig == null || contar(sig) >= CAPACIDAD_TRAMO) continue;
                    c.setTramoActual(sig);
                }
                cruzados.merge(actual, 1, Integer::sum);
                movidos.add(coches.get(i));
            }
            //Los que han avanzado pasan al final de la lista: así cruzan por orden de llegada
            coches.removeAll(movidos);
            coches.addAll(movidos);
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
                    sb.append(String.format("%-10s -> Reales: %2d | UDP: %2d | Bonus: %2d | %s%n",
                            tramo, contar(tramo), trafico.getCoches(tramo), trafico.getEspera(tramo),
                            verdes.contains(tramo) ? "VERDE" : "rojo"));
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

