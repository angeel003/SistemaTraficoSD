import java.util.List;

public class Ruta {
    public final List<String> nodos, tramos;
    public final double coste;

    public Ruta(List<String> nodos, List<String> tramos, double coste) {
        this.nodos = nodos;
        this.tramos = tramos;
        this.coste = coste;
    }

    public String siguienteTramo() {
        return tramos.isEmpty() ? null : tramos.get(0);
    }

    @Override
    public String toString() {
        return String.join(" -> ", nodos) + String.format("  (%.1f s)", coste);
    }
}
