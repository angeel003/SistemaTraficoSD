//Clase que representa los diferentes coches que interactúan en el los cruces y tramos
public class Coche {
    private String tramoActual; //Indica el tramo (origen-destino) en el que se encuentra en ese momento el vehículo
    private final String destino; // Indica el destino final del coche que corresponde a un nodo del entramado de la ciudad
    //CONSTRUCTOR
    public Coche(String tramoActual, String destino) {
        this.tramoActual = tramoActual;
        this.destino = destino;
    }
    //Método que permite obtener el tramo en el que se encuentra el coche
    public String getTramoActual()
    { 
        return tramoActual;
    }
    //Método que permite establcer el tramo donde se encuentra el vehículo al pasárselo como parámentro
    public void setTramoActual(String t)
    { 
        this.tramoActual = t;
    }
    //Método que permite obtener el destino del coche correspondiente
    public String getDestino()
    { 
        return destino;
    }
}
