public class MatrizUtil {
    private static final double INF = Double.POSITIVE_INFINITY;

    /** (M^k)_ij = nº de caminos de longitud k entre i y j. Semianillo (+,×). */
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
    public static double[][] potenciaMinPlus(double[][] w, int k) {
        int n = w.length;
        double[][] r = new double[n][n];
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
