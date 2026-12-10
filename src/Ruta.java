//Clase que representa el camino más rapido entre dos cruces

import java.util.List;

public class Ruta {
    //Declaramos los nodos: contendrán los cruces por los que pasa la ruta, en el orden correspondiente
    //Declaramos los tramos, indica los caminos que se recorren (nodo origen-nodo destino)
    //Si hay n cruces, hay n-1 tramos
    public final List<String> nodos, tramos; 
    public final double coste; //Constituyen los segundos que tardamos en realizar el trayecto
    //CONSTRUCTOR
    public Ruta(List<String> nodos, List<String> tramos, double coste) {
        this.nodos = nodos;
        this.tramos = tramos;
        this.coste = coste;
    }
    //Devuelve un String con el nombre del sigueinte tramo, o null si la lista es vacia
    public String siguienteTramo() {
        if (tramos.isEmpty())
            {
                return null;
            }
        else 
        {
            return tramos.get(0);
        }
    }

    @Override 
    //Método que convierte la ruta en String junto con el coste correspondiente para poder mostrarlo fácilmente
    //El formato será Ci -> Cj -> ... -> Cn  (coste s)
    public String toString() {
        return String.join(" -> ", nodos) + String.format("  (%.1f s)", coste);
    }
}
