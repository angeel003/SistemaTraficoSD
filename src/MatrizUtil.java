public class MatrizUtil {
    private static final double INF = Double.POSITIVE_INFINITY;

    // (M^k)_ij = nº de caminos distintos de longitud k entre i y j. Semianillo (+,×).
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

    // (W^k)_ij = coste mínimo con ≤ k aristas. Semianillo (min,+).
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
}
