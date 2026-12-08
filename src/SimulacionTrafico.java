import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
//Clase que se encarga de crear un simulacro de coches y semáforos en base a las clases definidas antes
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
    private final List<String> entradas = new ArrayList<>(); //Entradas a la ciudad
//CONSTRUCTOR
    public SimulacionTrafico() {
        trafico = new Trafico(LanzadorCamaras.TRAMOS_CIUDAD); //Construimos el grafo y las matrices
        for (String[] cruce : LanzadorCamaras.TRAMOS_CIUDAD)
            for (String tramo : cruce) 
                if (tramo.startsWith("Ext")) entradas.add(tramo); //guardamos las entradas de la ciudad que se caracterizan por llamarse Ext
        synchronized (coches) {
            for (int i = 0; i < NUM_COCHES; i++) coches.add(crearCoche()); //Creamos tantos coches como hayamos definido previamente, en este caso 30
            actualizarEstadoDirecto(); //Actualizamos el estado del tráfico
        }
        if (USAR_UDP) {
            //Creamos un hilo nuevo que ejecuta la clase receptorUDP
            Thread hilo = new Thread(new ReceptorUDP(trafico, LanzadorCamaras.PUERTO_UDP));
            hilo.setDaemon(true); //Definimos el hilo como Daemon, es decir, ccuando el main termina el hilo muere automáticamente
            //Esto es necesario ya que receptorUDP tiene un bucle infinito para poder recibir los mensajes de las cámaras, así que es necesario que termine su ejecución cuando termina el main
            hilo.start(); //Arranca el hilo
        }
    }
    //Método que devuelve una lista de coches
    public List<Coche> getCoches() { return coches; }

    //Método que crea un coche nuevo con un destino asignado
    private Coche crearCoche() {
        String tramo = entradas.get(azar.nextInt(entradas.size())); //Creamos el coche en una entrada aleatoria
        String cruce = tramo.substring(tramo.indexOf('-') + 1); //Obtenemos el cruce al que llega el coche al entrar a la ciudad
        //Solo elegimos entre los destinos a los que de verdad se puede llegar, descartando el cruce actual
        List<String> posibles = new ArrayList<>();
        for (int i = 1; i <= 6; i++) {
            String d = "C" + i;
            if (!d.equals(cruce) && trafico.rutaMasRapida(cruce, d, atascados) != null) posibles.add(d); //Añadimos el cruce si no es en el que estamos y existe un camino alcanzable al nuevo cruce
        }
        return new Coche(tramo, posibles.get(azar.nextInt(posibles.size())));
        //Devuelve un nuevo coche que entra por el nodo elegido y tienen como destino uno de los válidos, teneindo en cuenta la estructura de la ciudad
    }
    //Método que cuenta cuántos coches hay en un tramo dado
    private int contar(String tramo) {
        int c = 0;
        for (Coche co : coches) if (co.getTramoActual().equals(tramo)) c++; //Recorre cada coche y comprueba si esta en el tramo pasado como parámetro. En ese caso, suma uno al contador de coches
        return c;
    }
    //Recorre todos los tramos de la ciudad y cuenta los coches que hay para dárselo a trafico, para recalcular la matriz de coches y volver a hallar el tiempo en atravesar cada tramo
    private void actualizarEstadoDirecto() {
        for (String[] cruce : LanzadorCamaras.TRAMOS_CIUDAD)
            for (String tramo : cruce)
                trafico.setCoches(tramo, contar(tramo)); //Actualiza el flujo de coches con los coches que cuenta usando el método contar
    }

    //Un semáforo en verde por cruce, elegido con los datos de las cámaras
    //Método que recalcula qué tramo hay en verde en cada cruce
    private void cambiarSemaforos() {
        verdes.clear(); //Vacía el conjunto de verdes
        for (String[] entrantes : LanzadorCamaras.TRAMOS_CIUDAD) {
            String verde = trafico.elegirVerde(entrantes); //
            if (verde != null) verdes.add(verde); //si no estaba ya en verdes, se añade
        }
    }
//Método que  mueve los coches según los semáforos, el tráfico y los atascos
    public void moverCoches() {
        synchronized (coches) {
            //Si no usamos UDP, la simulación le pasa directamente la cantidad de coches a tráfico    
            // Si usamos UDP, esto ya lo hace ReceptorUDP
            if (!USAR_UDP) actualizarEstadoDirecto();
            //Actualizamos los semáforos según los ticks
            if (turno++ % TURNOS_VERDE == 0) cambiarSemaforos();
            
            Map<String, Integer> cruzados = new HashMap<>(); //Coches que han salido de cada tramo en este turno
            List<Coche> movidos = new ArrayList<>(); //Lista de coches que sí han avanzado en este tick.
            //Analizamos el estado de cada coche
            for (int i = 0; i < coches.size(); i++) {
                Coche c = coches.get(i);
                String actual = c.getTramoActual();
                //Si está en rojo o ya han pasado demasiados, el coche espera
                if (!verdes.contains(actual) || cruzados.getOrDefault(actual, 0) >= COCHES_POR_TURNO) continue;
                //Extraemos el cruce al que llega el coche
                String cruce = actual.substring(actual.indexOf('-') + 1);
                //Si el cruce está atascado, el coche espera
                if (atascados.contains(cruce)) continue;
                //Si el coche llega al destino, se reemplaza con otro coche con nuevo origen y destino
                if (cruce.equals(c.getDestino())) {
                    coches.set(i, crearCoche());
                } else {
                    //Si el coche no ha llegado a su destino, se calcula la ruta más rápida a su detino y avanza un tramo
                    Ruta ruta = trafico.rutaMasRapida(cruce, c.getDestino(), atascados);
                    if (ruta == null) continue;
                    String sig = ruta.siguienteTramo(); //Priemr tramo de la ruta óptima que debe tomar ahora el coche
                    // Si no hay siguiente tramo o el tramo siguiente ya está lleno (capacidad física), el coche no puede avanzar, así que espera
                    if (sig == null || contar(sig) >= CAPACIDAD_TRAMO) continue;
                    //Avanza el coche al siguiente tramo
                    c.setTramoActual(sig);
                }
                //Si 'actual' no está en el mapa: put(actual, 1).
                //Registramos el movimiento, contando cuántos coches han cruzado cada tramo en este tick
                cruzados.merge(actual, 1, Integer::sum);
                //Guardamos el coche movido para reordenar la lista al final
                movidos.add(coches.get(i));
            }
            //Los que han avanzado pasan al final de la lista: así cruzan por orden de llegada
            coches.removeAll(movidos);
            coches.addAll(movidos);
        }
    }
    //Método que atasca el cruce si no lo está o lo desatasca si ya lo estaba
    public void cambiarAtasco(String cruce) {
        if (!cruce.matches("C[1-6]")) {
            System.out.println("Cruce no valido: " + cruce + " (usa C1..C6)");
            return;
        //Comprobamos que el cruce pasado como parámetro existe
        }
        if (atascados.contains(cruce)) {
            atascados.remove(cruce); //Si el cruce está atascado, lo desatasca
            System.out.println("Cruce " + cruce + " desatascado");
        } else {
            atascados.add(cruce); //Si el cruce no estaba atascado, lo atasca
            System.out.println("Cruce " + cruce + " ATASCADO (desviando trafico)");
        }
    }
    //Método que nos da información del estado de las carreteras.
     public String getResumen() {
        StringBuilder sb = new StringBuilder("\n--- ESTADO DEL TRAFICO ---\n");
        synchronized (coches) {
            for (String[] cruce : LanzadorCamaras.TRAMOS_CIUDAD)
                for (String tramo : cruce)
                    //Para cada tramo se muestra el número de coches en el tramo, el número de coches reportados por las cámaras, el bonus de espera por congestión y el estado del semáforo del tramo
                    sb.append(String.format("%-10s -> Reales: %2d | UDP: %2d | Bonus: %2d | %s%n",
                            tramo, contar(tramo), trafico.getCoches(tramo), trafico.getEspera(tramo),
                            verdes.contains(tramo) ? "VERDE" : "rojo"));
            //También nos muestra la lista de cruces atascados
            sb.append("Cruces atascados: ").append(atascados).append("\n");
        }
        return sb.toString();
    }
}

