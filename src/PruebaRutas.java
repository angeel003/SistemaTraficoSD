import java.util.Set;
//Clase que se utiliza para realizar pruebas sobre el código, incluye el main y muestra por pantalla las diferentes rutas que se van calculando
public class PruebaRutas {
    public static void main(String[] args) {
        Trafico t = new Trafico(LanzadorCamaras.TRAMOS_CIUDAD);
        System.out.println("--- MARCO TEORICO: M^k[C1][C3] ---");
        
        for (int k = 1; k <= 6; k++)
            System.out.println("M^" + k + "[C1][C3] = " + t.numeroCaminos("C1", "C3", k));
        System.out.println("\nSin trafico:   " + t.rutaMasRapida("C1", "C3", Set.of()));
        t.setCoches("C1-C2", 20);
        System.out.println("C1-C2 lleno:   " + t.rutaMasRapida("C1", "C3", Set.of()));
        t.setCoches("C1-C5", 20);
        System.out.println("C1-C2 y C1-C5: " + t.rutaMasRapida("C1", "C3", Set.of()));
        System.out.println("C2 bloqueado:  " + t.rutaMasRapida("C1", "C3", Set.of("C2")));

        t.setCoches("C1-C2", 8);
        t.setCoches("C1-C5", 2);
        t.setCoches("C5-C2", 1);
        t.setCoches("C2-C3", 2);
        Ruta ruta = t.rutaMasRapida("C1", "C3", Set.of());
        System.out.printf("%nRuta optima (min, +) C1->C3: %s%n", ruta);
    }
}
