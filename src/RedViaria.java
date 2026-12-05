import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class RedViaria {
    static final double TIEMPO_BASE_DEF = 10.0;
    static final int    CAPACIDAD_DEF   = 12;

    private final List<String> vertices = new ArrayList<>();
    private final Map<String, Integer> indice = new HashMap<>();
    private final List<List<Tramo>> adyacencia = new ArrayList<>();
    private final int[][] matrizM;

    public RedViaria(String[][] tramosCiudad) {
        this(tramosCiudad, TIEMPO_BASE_DEF, CAPACIDAD_DEF);
    }

    public RedViaria(String[][] tramosCiudad, double tiempoBase, int capacidad) {
        // 1) Registrar todos los vertices
        for (String[] grupo : tramosCiudad)
            for (String nombreTramo : grupo) {
                int g = nombreTramo.indexOf('-');
                if (g <= 0 || g >= nombreTramo.length() - 1)
                    throw new IllegalArgumentException("Tramo mal formado: " + nombreTramo);
                registrarVertice(nombreTramo.substring(0, g));
                registrarVertice(nombreTramo.substring(g + 1));
            }

        // 2) Matriz de adyacencia y lista de aristas
        int n = vertices.size();
        matrizM = new int[n][n];
        for (String[] grupo : tramosCiudad)
            for (String nombreTramo : grupo) {
                int g = nombreTramo.indexOf('-');
                String u = nombreTramo.substring(0, g);
                String v = nombreTramo.substring(g + 1);
                int iu = indice.get(u), iv = indice.get(v);
                if (matrizM[iu][iv] == 0) {
                    matrizM[iu][iv] = 1;
                    adyacencia.get(iu).add(new Tramo(nombreTramo, u, v, tiempoBase, capacidad));
                }
            }
    }

    private void registrarVertice(String v) {
        if (!indice.containsKey(v)) {
            indice.put(v, vertices.size());
            vertices.add(v);
            adyacencia.add(new ArrayList<>());
        }
    }

    public int numVertices()            { return vertices.size(); }
    public int indiceDe(String v)       { return indice.getOrDefault(v, -1); }
    public String nombreDe(int i)       { return vertices.get(i); }
    public List<Tramo> salientes(int u) { return adyacencia.get(u); }
    public int[][] matrizAdyacencia()   { return matrizM; }
}
