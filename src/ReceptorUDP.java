//Importamos los objetos para programar la comunicación por medio de soskets UDP 
import java.net.DatagramPacket;  //Representa un mensaje UDP
import java.net.DatagramSocket; //Representa un punto de conexión UDP, a través del cual podemos enviar y recibir datagramas UDP

public class ReceptorUDP implements Runnable {
    private final Trafico trafico; //Guarda referencia al Trafico compartido para calcular rutas
    private final int puerto; //Guarda el número del puerto en el que escucha el socket

    //CONSTRUCTOR
    public ReceptorUDP(Trafico trafico, int puerto) {
        this.trafico = trafico;
        this.puerto = puerto;
    }

    @Override
    //Método que recibe los mensajes UDP enviados por las cámaras, para enviar los datos a Trafico y actualizar el estado de los tramos
    public void run() {
        DatagramSocket socket = null;
        
        try {
            socket = new DatagramSocket(puerto); //Intenta abrir un socket UDP en el puerto indicado
            byte[] buffer = new byte[2048]; //El socket tiene un buffer de tamaño 2048 bytes, para recibir los mensajes
            while (true) 
            {//Permite escuchar los mensajes de forma indefinida  {
                DatagramPacket pkt = new DatagramPacket(buffer, buffer.length); //Crea un mensaje vacío, que contendrá la infromación recibida
                socket.receive(pkt); //Cuando llega el mensaje, se guarda la información en pkt
                trafico.actualizar(new String(pkt.getData(), 0, pkt.getLength())); //Convierte a texto los bytes que le han llegado como mensaje, empezando a leer en el byte 0 hasta la longitud del mensaje que llegó
                //El mensaje recibido, se lo pasa a trafico, para que actualice la situación    
            }
        } catch (Exception e) {
        //si no se puede crear el socket en el puerto indcado, muestra el mensaje propio de la excepción por pantalla
            System.out.println("[ReceptorUDP] " + e.getMessage());
        }
        finally {
            if (socket != null && !socket.isClosed()) 
            {  // Cerrramos el socket si no se ha cerrado
                socket.close();      
            }
        }
    }
}

