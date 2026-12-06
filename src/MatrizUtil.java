//Clase que guarda los métodos usados para calcular las operaciones matriciales vistas en el marco teórico del trabajo
//Implementa las potencias de matrices en los semianillos (+,×) y (min,+)."
public class MatrizUtil {
    private static final double INF = Double.POSITIVE_INFINITY;

  
   //Método que dado una matriz de adyacencia m y un entero k, devuelve una matriz donde cada entrada [i][j] es el número de caminos distintos de longitud k entre el cruce i y el cruce j
   //Según la teoría, este método calcula M^k, ya que (M^k)_{i,j} = nº de caminos de longitud k entre i y j
    public static long[][] potenciaCaminos(int[][] m, int k) {
        int n = m.length; //Obtenemos el tamaño de la matriz
        long[][] r = new long[n][n]; //Creamos una matriz cuadrada de esas dimensiones
        for (int i = 0; i < n; i++) r[i][i] = 1L; //Escribimos en la diagonal todo 1's (el camino de un nodo a sí mismo en 0 pasos es 1 mientras que de un nodo a otro distinto en 0 pasos es 0 )
        //Obtenemos una matriz con 1's en la diagonal en formato long 
        for (int c = 0; c < k; c++) //se ejecuta la multiplicación exactamente k veces (obtenemos m^k)
        {
            long[][] next = new long[n][n]; //Creamos una matriz vacia donde se acumula el producto rxm
            for (int i = 0; i < n; i++)
                for (int j = 0; j < n; j++)
                    for (int l = 0; l < n; l++)
                        next[i][j] += r[i][l] * m[l][j]; //Multiplicación de matrices
            r = next;
        }
        return r;
    }

    /** (W^k)_ij = coste mínimo con ≤ k aristas. Semianillo (min,+). */
    //Método que dada una matriz de pesos y un entero k como máximo de aristas por los que pasa, devuelve una matriz donde cada entrada [i][j] es el coste mínimo para ir de i a j con como máximo k aristas
    //Es decir, el resultado es el coste minimo para ir de cada nodo a otro
    public static double[][] potenciaMinPlus(double[][] w, int k) {
        int n = w.length; //Obtenemos la dimensión
        double[][] r = new double[n][n]; //Creamos una nueva matriz cuadrada de tamaño n
        //Usa el producto min-plus que consiste en minimizar y sumar
       for (int i = 0; i < n; i++)
           for (int j = 0; j < n; j++)
                if (i == j) {
                    r[i][j] = 0.0;
                } else {
                    r[i][j] = INF;
        } //La matriz tiene 0's en la diagonal, infinito en el resto (moverse de un nodo al mismo tiene coste 0 pero moverse de un nodo a uno distinito sin aristas no es posible (asignamos infinito)
        for (int c = 0; c < k; c++) //Se hace el cálculo k veces, al final del bucle tenemor W^k
        {
            double[][] next = new double[n][n]; //Creamos una matriz donde se almacena el resultado
            for (int i = 0; i < n; i++)
                for (int j = 0; j < n; j++) {
                    double min = INF; //Empezamos diciendo que el mínimo es infinito (no hay camino)
                    for (int l = 0; l < n; l++)//Para ir de i a j, prueba pasar por cada posible l
                    {
                        if (r[i][l] == INF || w[l][j] == INF) continue; //Si no hay camino de i a l (r[i][l] == INF) o de l a j (es decir, w[l][j] == INF) seguimos 
                        double v = r[i][l] + w[l][j]; //Lo que cuesta ir por l es lo que cuesta salir de i y llegar a l más lo que cuesta ir de l a j
                        if (v < min) min = v; //Actualizamos el mínimo si es necesario
                    }
                    next[i][j] = min;
                }
            r = next;
        }
        return r;
    }

    /** (W^k)_ij en (min,+) reconstruyendo el primer salto 'siguiente[i][j]' de la ruta óptima. */
    //Método que dada una matriz de pesos, un entero (máximo de aristas) y una matriz vacía, devuelve una matriz con los costes mínimos y rellena la matriz vacía con el primer trazo hacia el camino óptimo de i a j
    //La esencia es la misma que el método potenciaMinPlus pero además indica el primer paso del camino óptimo
    public static double[][] potenciaMinPlusConCamino(double[][] w, int k, int[][] siguiente) {
        int n = w.length;
        double[][] r = new double[n][n];

        for (int i = 0; i < n; i++) {
            for (int j = 0; j < n; j++) {
                if (i == j) {
                    r[i][j] = 0.0;
                    siguiente[i][j] = i;
                } else {
                    r[i][j] = w[i][j];
                    siguiente[i][j] = (w[i][j] < INF) ? j : -1;
                }
            }
        }

        for (int paso = 1; paso < k; paso++) {
            double[][] next = new double[n][n];
            int[][] nextSig = new int[n][n];

            for (int i = 0; i < n; i++) {
                for (int j = 0; j < n; j++) {
                    double min = r[i][j];
                    int mejorSalto = siguiente[i][j];

                    for (int l = 0; l < n; l++) {
                        if (r[i][l] == INF || w[l][j] == INF) continue;
                        double candidato = r[i][l] + w[l][j];
                        if (candidato < min) {
                            min = candidato;
                            mejorSalto = siguiente[i][l];
                        }
                    }
                    next[i][j] = min;
                    nextSig[i][j] = mejorSalto;
                }
            }
            r = next;
            for (int i = 0; i < n; i++) {
                System.arraycopy(nextSig[i], 0, siguiente[i], 0, n);
            }
        }
        return r;
    }
}
