import java.util.List;

public class Ruta {
    public final List<String> nodos;   // [C1, C5, C2, C3]
    public final List<String> tramos;  // [C1-C5, C5-C2, C2-C3]
    public final double coste;         // segundos

    public Ruta(List<String> nodos, List<String> tramos, double coste) {
        this.nodos = nodos;
        this.tramos = tramos;
        this.coste = coste;
    }

    public String siguienteTramo() {
    if (tramos.isEmpty()) {
        return null;
    } else {
        return tramos.get(0);
        }
    }


    @Override
    public String toString() {
        return String.join(" -> ", nodos) + String.format("  (%.1f s)", coste);
    }
}
