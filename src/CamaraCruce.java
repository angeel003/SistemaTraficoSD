/*******************************************************
* CamaraCruce: Hilo que vigila un cruce concreto,
* cuenta cuantos coches hay en cada tramo entrante y
* los envia por UDP al receptor de trafico.
*
********************************************************/

import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.util.List;

public class CamaraCruce implements Runnable {

    private String idCruce;
    private String[] tramos;
    private List<Coche> coches;
    private String hostServidor;
    private int puertoUDP;

    private volatile boolean activo = true;

    // Inicializa la camara con el cruce, sus tramos entrantes, la lista de coches y el destino UDP
    public CamaraCruce(String idCruce, String[] tramos, List<Coche> coches,
            String hostServidor, int puertoUDP) {
        this.idCruce = idCruce;
        this.tramos = tramos;
        this.coches = coches;
        this.hostServidor = hostServidor;
        this.puertoUDP = puertoUDP;
    }

    // Detiene de forma segura el bucle principal del hilo de la camara
    public void detener() {
        activo = false;
    }

    // Cuenta los coches que se encuentran actualmente en un tramo concreto
    private int contarCochesEnTramo(String nombreTramo) {
        int contador = 0;
        //synchronized evita errores si la simulacion mueve coches mientras contamos
        synchronized (coches) {
            for (int i = 0; i < coches.size(); i++) {
                if (coches.get(i).getTramoActual().equals(nombreTramo)) {
                    contador++;
                }
            }
        }
        return contador;
    }

    // Hilo principal: cuenta coches por tramo y envia el paquete UDP cada 1500 ms
    public void run() {
        DatagramSocket socket = null;
        try {
            socket = new DatagramSocket();
            InetAddress direccion = InetAddress.getByName(hostServidor);

            while (activo) {
                // Construye el mensaje UDP con formato "CAMARA;C3;C2-C3:8;Ext3-C3:2" (o 3 tramos en C5)
                StringBuilder msg = new StringBuilder("CAMARA;").append(idCruce);

                for (int i = 0; i < tramos.length; i++) {
                    int numCoches = contarCochesEnTramo(tramos[i]);
                    msg.append(";").append(tramos[i]).append(":").append(numCoches);
                }

                // Envia el datagrama al receptor UDP y espera 1500 ms hasta la siguiente lectura
                byte[] datos = msg.toString().getBytes();
                DatagramPacket paquete = new DatagramPacket(datos, datos.length, direccion, puertoUDP);
                socket.send(paquete);

                Thread.sleep(1500);
            }
        } catch (InterruptedException e) {
            //fin del hilo
        } catch (Exception e) {
            System.out.println("Error en camara " + idCruce + ": " + e.getMessage());
        } finally {
            // Cierra el socket UDP al finalizar el hilo
            if (socket != null && !socket.isClosed()) {
                socket.close();
            }
        }
    } //fin run
} //fin clase CamaraCruce
