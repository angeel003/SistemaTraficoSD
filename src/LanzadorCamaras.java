/*******************************************************
* LanzadorCamaras: Arranca los 6 hilos de camaras
* conectandolos a la lista de coches de la simulacion.
********************************************************/

import java.util.List;
import java.util.Scanner;

public class LanzadorCamaras {

    // IP y puerto UDP donde escucha el servidor
    static String HOST_SERVIDOR = "localhost";
    static int PUERTO_UDP = 5000;

    // mapa de calles que entran a cada cruce (C5 tiene 3 calles).
    // Si cambiamos los nombres de los cruces o anadimos calles, hay que tocar esto.
    static String[][] TRAMOS_CIUDAD = {
        {"Ext1-C1", "Ext2-C1"},             // C1
        {"C1-C2", "C5-C2"},                 // C2
        {"C2-C3", "Ext3-C3"},               // C3
        {"Ext4-C4", "C1-C4"},               // C4
        {"C1-C5", "C6-C5", "C4-C5"},        // C5 (cruce de 3 calles)
        {"Ext5-C6", "C3-C6"}                // C6
    };

    static volatile boolean ejecutando = true;

    public static void main(String[] args) {
        // Inicia la simulacion de trafico y obtiene la lista compartida de coches
        final SimulacionTrafico simulacion = new SimulacionTrafico();
        List<Coche> listaCoches = simulacion.getCoches();

        // Hilo que mueve los coches periodicamente cada 1500 ms
        Thread hiloTrafico = new Thread(new Runnable() {
            public void run() {
                while (ejecutando) {
                    simulacion.moverCoches();
                    try {
                        Thread.sleep(1500);
                    } catch (InterruptedException e) {
                        break;
                    }
                }
            }
        });
        hiloTrafico.start();

        //lanzamos 1 hilo CamaraCruce por cruce pasando la lista de coches
        CamaraCruce[] camaras = new CamaraCruce[TRAMOS_CIUDAD.length];
        for (int i = 0; i < TRAMOS_CIUDAD.length; i++) {
            String id = "C" + (i + 1);
            camaras[i] = new CamaraCruce(id, TRAMOS_CIUDAD[i], listaCoches, HOST_SERVIDOR, PUERTO_UDP);
            Thread t = new Thread(camaras[i]);
            t.start();
        }

        System.out.println("=== SISTEMA DE CAMARAS EN CRUCES ===");
        System.out.println("Contando coches en cada tramo y enviando UDP a " + HOST_SERVIDOR + ":" + PUERTO_UDP);
        System.out.println("Escribe un cruce (ej: C3) para atascar/desatascar, 'RESUMEN' o 'SALIR':");

        // Lee comandos por consola para consultar el resumen, atascar/desatascar cruces o salir
        Scanner sc = new Scanner(System.in);
        while (sc.hasNextLine()) {
            String linea = sc.nextLine().trim().toUpperCase();

            if (linea.equals("SALIR")) {
                ejecutando = false;
                for (int i = 0; i < camaras.length; i++) {
                    camaras[i].detener();
                }
                System.out.println("Camaras detenidas.");
                break;
            } else if (linea.equals("RESUMEN")) {
                System.out.println(simulacion.getResumen());
            } else if (linea.startsWith("C")) {
                simulacion.cambiarAtasco(linea);
            }
        }
        sc.close();
    } //fin main
} //fin clase LanzadorCamaras
