/**
 * Arista dirigida con coste BPR:
 *   t = t0 * (1 + alpha * (q/c)^beta)
 *   t0 = tiempoBase, q = coches, c = capacidad
 */
public class Tramo {
    static final double ALFA = 1.0;
    static final double BETA = 2.0;

    private final String nombre;
    private final String origen;
    private final String destino;
    private final double tiempoBase;
    private final int capacidad;

    public Tramo(String nombre, String origen, String destino,
                 double tiempoBase, int capacidad) {
        if (capacidad <= 0) throw new IllegalArgumentException("capacidad > 0");
        if (tiempoBase <= 0) throw new IllegalArgumentException("tiempoBase > 0");
        this.nombre = nombre;
        this.origen = origen;
        this.destino = destino;
        this.tiempoBase = tiempoBase;
        this.capacidad = capacidad;
    }

    /** Tiempo estimado con 'coches' dentro (BPR). */
    public double coste(int coches) {
        double ocup = (double) coches / capacidad;
        return tiempoBase * (1.0 + ALFA * Math.pow(ocup, BETA));
    }

    public String getNombre()  { return nombre; }
    public String getOrigen()  { return origen; }
    public String getDestino() { return destino; }
}
