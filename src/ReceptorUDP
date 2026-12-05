import java.net.DatagramPacket;
import java.net.DatagramSocket;

public class ReceptorUDP implements Runnable {
    private final Trafico trafico;
    private final int puerto;

    public ReceptorUDP(Trafico trafico, int puerto) {
        this.trafico = trafico;
        this.puerto = puerto;
    }

    @Override
    public void run() {
        try (DatagramSocket socket = new DatagramSocket(puerto)) {
            byte[] buffer = new byte[2048];
            while (true) {
                DatagramPacket pkt = new DatagramPacket(buffer, buffer.length);
                socket.receive(pkt);
                trafico.actualizar(new String(pkt.getData(), 0, pkt.getLength()));
            }
        } catch (Exception e) {
            System.out.println("[ReceptorUDP] " + e.getMessage());
        }
    }
}
