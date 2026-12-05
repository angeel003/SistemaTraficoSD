public class Coche {
    private String tramoActual;
    private final String destino;

    public Coche(String tramoActual, String destino) {
        this.tramoActual = tramoActual;
        this.destino = destino;
    }

    public String getTramoActual()         { return tramoActual; }
    public void   setTramoActual(String t) { this.tramoActual = t; }
    public String getDestino()             { return destino; }
}
