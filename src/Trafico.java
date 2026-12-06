import java.util.*;
//import Entrada.MyInput;

public class Trafico {
    private static final double ALFA = 1.0;
    private static final double BETA = 2.0;
    private static final double TIEMPO_BASE = 10.0;
    private static final int CAPACIDAD   = 12;
    private static final double PENALIZACION_ATASCO = 1000.0;
    private static final double INF = Double.POSITIVE_INFINITY; //infinito
    private final int[][] validos;
    private final int[][] coches;
    private final double[][] tiempo;
    private final int cruces;
    private final String[] nombres;
    private final Map<String, Integer> indice;
    /* public Trafico(){
        ArrayList<String> texto= new ArrayList<>();

        System.out.println("Introduce la ruta del archivo con las carreteras:");
        Scanner s = new Scanner(System.in);
        texto=MyInput.leeFichero(s.next());
        cruces=texto.size();

        validos=convertirAMatriz(texto);
        coches=validos;  //Truco para fijar el tamaño de la matriz
        tiempo  = new double[cruces][cruces];
        nombres = new String[cruces];
        indice  = new HashMap<>();
        for (int i = 0; i < cruces; i++) {
            nombres[i] = "C" + (i + 1);
            indice.put(nombres[i], i);
        }
        
        for(int i=0; i<cruces; i++)
        {
            for(int j=0; j<cruces; j++){
                if (validos[i][j]==1){
                    System.out.println("Introduce los coches de la calle que sale del cruce " + (i+1) +" y llega hasta el cruce " + (j+1) +":");
                    coches[i][j]=s.nextInt();
                }
                else{
                    coches[i][j]=0;
                }
                recalcularTiempo(i, j);
            }
        }
    }
    */
    public Trafico(String[][] tramosCiudad) {
        LinkedHashSet<String> set = new LinkedHashSet<>();
        for (String[] grupo : tramosCiudad){
            for (String t : grupo) {
                int g = t.indexOf('-');
                if (g <= 0 || g >= t.length() - 1)
                    throw new IllegalArgumentException("Tramo mal formado: " + t);
                set.add(t.substring(0, g));
                set.add(t.substring(g + 1));
            }
        }
        nombres = set.toArray(new String[0]);
        cruces  = nombres.length;
        indice = new HashMap<>();
        for (int i = 0; i < cruces; i++) indice.put(nombres[i], i);

        validos = new int[cruces][cruces];
        coches  = new int[cruces][cruces];
        tiempo  = new double[cruces][cruces];

        for (String[] grupo : tramosCiudad){
            for (String t : grupo) {
                int g = t.indexOf('-');
                int iu = indice.get(t.substring(0, g));
                int iv = indice.get(t.substring(g + 1));
                validos[iu][iv] = 1;
            }
        }
        for (int i = 0; i < cruces; i++)
            for (int j = 0; j < cruces; j++)
                recalcularTiempo(i, j);
    }


    public static int[][] convertirAMatriz(ArrayList<String> lineas) {
        int[][] matriz = new int[lineas.size()][];
        for (int i = 0; i < lineas.size(); i++) {
            // Quita espacios, comas o puntos y coma, si los hay
            String fila = lineas.get(i).replaceAll("[\\s,;]", "");
            matriz[i] = new int[fila.length()];
            for (int j = 0; j < fila.length(); j++) {
                matriz[i][j] = fila.charAt(j) - '0'; // '0' -> 0, '1' -> 1
            }
        }

        return matriz;
    }

    public void MostrarTrafico(){
        for(int i = 0; i< cruces; i++){
            for(int j = 0; j< cruces; j++){
                System.out.print(coches[i][j] + " ");
            }
            System.out.println();
        }
    }
public synchronized void actualizar(String mensaje) {
    try {
        String[] partes = mensaje.trim().split(";");
        if (partes.length < 3 || !partes[0].equals("CAMARA")) return;
        for (int i = 2; i < partes.length; i++) {
            String[] dato = partes[i].split(":");
            setCoches(dato[0], Integer.parseInt(dato[1]));
        }
    } catch (Exception e) {
        System.out.println("Mensaje UDP invalido: " + mensaje);
    }
}
     public synchronized void setCoches(String tramo, int n) {
        int g = tramo.indexOf('-');
        if (g <= 0 || g >= tramo.length() - 1) return;
        Integer i = indice.get(tramo.substring(0, g));
        Integer j = indice.get(tramo.substring(g + 1));
        if (i == null || j == null || validos[i][j] == 0) return;
        coches[i][j] = Math.max(0, n);
        recalcularTiempo(i, j);
    }
    public synchronized int getCoches(String tramo) {
        int g = tramo.indexOf('-');
        if (g <= 0 || g >= tramo.length() - 1) return 0;
        Integer i = indice.get(tramo.substring(0, g));
        Integer j = indice.get(tramo.substring(g + 1));
        if (i == null || j == null) return 0;
        return coches[i][j];
    }

private void recalcularTiempo(int i, int j) {
    if (i == j) {
        tiempo[i][j] = 0.0;
    } else if (validos[i][j] == 0) {
        tiempo[i][j] = INF;
    } else {
        double ocup = (double) coches[i][j] / CAPACIDAD; //grado de ocupacion de la calle
        tiempo[i][j] = TIEMPO_BASE * (1.0 + ALFA * Math.pow(ocup, BETA));
    }
}
    //Devuelve (M^k)_{s,t} = nº de caminos de longitud k.
    public long numeroCaminos(String origen, String destino, int k) {
    Integer s = indice.get(origen), t = indice.get(destino);
    if (s == null || t == null || k < 0) return 0L;
    return MatrizUtil.potenciaCaminos(validos, k)[s][t];
}
    // Ruta más rápida calculada mediante potencias en el semianillo (min, +)
    public synchronized Ruta rutaMasRapida(String origen, String destino, Set<String> atascados) {
        Integer s = indice.get(origen), t = indice.get(destino);
        if (s == null || t == null) return null;
        if (s.equals(t)) return new Ruta(List.of(origen), List.of(), 0.0);

        // Construimos la matriz W aplicando penalización si algún cruce destino está atascado
        double[][] w = new double[cruces][cruces];
        for (int i = 0; i < cruces; i++) {
            for (int j = 0; j < cruces; j++) {
                w[i][j] = tiempo[i][j];
                if (w[i][j] < INF && i != j && atascados != null && atascados.contains(nombres[j])) {
                    w[i][j] += PENALIZACION_ATASCO;
                }
            }
        }

        // Elevamos W^(n-1) en (min, +) y obtenemos la matriz de saltos 'siguiente'
        int[][] siguiente = new int[cruces][cruces];
        double[][] costes = MatrizUtil.potenciaMinPlusConCamino(w, cruces - 1, siguiente);

        if (costes[s][t] == INF || siguiente[s][t] == -1) return null;

        // Reconstruimos los nodos y tramos siguiendo 'siguiente' desde s hasta t
        List<String> nodos = new ArrayList<>();
        List<String> tramos = new ArrayList<>();
        int actual = s;
        nodos.add(nombres[actual]);

        while (actual != t) {
            int prox = siguiente[actual][t];
            tramos.add(nombres[actual] + "-" + nombres[prox]);
            nodos.add(nombres[prox]);
            actual = prox;
        }

        return new Ruta(nodos, tramos, costes[s][t]);
    }
}
