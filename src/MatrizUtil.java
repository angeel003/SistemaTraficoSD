//CLase que guarda los métodos usados para calcular las operaciones matriciales vistas en el marco teórico del trabajo
//Implementa las potencias de matrices en los semianillos (+,×) y (min,+)."
public class MatrizUtil {
    private static final double INF = Double.POSITIVE_INFINITY;

    /** (M^k)_ij = nº de caminos de longitud k entre i y j. Semianillo (+,×). */
   //Método que dado una matriz de adyacencia y un entero, devuelve una matriz donde cada entrada [i][j] es el número de caminos distintos de longitud k entre el cruce i y el cruce j
    public static long[][] potenciaCaminos(int[][] m, int k) {
        int n = m.length;
        long[][] r = new long[n][n];
        for (int i = 0; i < n; i++) r[i][i] = 1L;
        for (int c = 0; c < k; c++) {
            long[][] next = new long[n][n];
            for (int i = 0; i < n; i++)
                for (int j = 0; j < n; j++)
                    for (int l = 0; l < n; l++)
                        next[i][j] += r[i][l] * m[l][j];
            r = next;
        }
        return r;
    }

    /** (W^k)_ij = coste mínimo con ≤ k aristas. Semianillo (min,+). */
    //Método que dada una matriz de pesos y un entero k como máximo de aristas por los que pasa, devuelve una matriz donde cada entrada [i][j] es el coste mínimo para ir de i a j con como máximo k aristas
    //Es decir, el resultado es el coste minimo para ir de cada nodo a otro
    public static double[][] potenciaMinPlus(double[][] w, int k) {
        int n = w.length;
        double[][] r = new double[n][n];
        //Usa el producto min-plus que consiste en minimizar y sumar
        for (int i = 0; i < n; i++)
            for (int j = 0; j < n; j++)
                r[i][j] = (i == j) ? 0.0 : INF;
        for (int c = 0; c < k; c++) {
            double[][] next = new double[n][n];
            for (int i = 0; i < n; i++)
                for (int j = 0; j < n; j++) {
                    double min = INF;
                    for (int l = 0; l < n; l++) {
                        if (r[i][l] == INF || w[l][j] == INF) continue;
                        double v = r[i][l] + w[l][j];
                        if (v < min) min = v;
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
