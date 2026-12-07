import java.util.*;
//import Entrada.MyInput;
//Clase que representa el tráfico, recibe las señales de las cámaras y calucla las rutas más rápidas en base al estado de las carreteras
public class Trafico {
    private static final double ALFA = 1.0; //alfa de BPR
    private static final double BETA = 2.0; //beta de BPR
    private static final double TIEMPO_BASE = 10.0; //segundos que tardas en recorrer un tramo sin coches
    private static final int CAPACIDAD   = 12; //Coches que pueden circular por cada tramo sin que se bloquee la carretera
    private static final double PENALIZACION_ATASCO = 1000.0;
    private static final double INF = Double.POSITIVE_INFINITY; //infinito
    private final int[][] validos; //Matriz de adyacencia- vale 1 si existe el camino i→j y 0 si no existe
    private final int[][] coches; //Matriz que guarda los coches que hay en cada calle
    private final int[][] espera; //Matriz que guarda el tiempo que ha pasado en cada calle antes de encender un semáforo.
    private final double[][] tiempo; //Coste calculado con BPR de cada calle
    private final int cruces; //Número de nodos
    private final String[] nombres; //Guarda los nombres de los nodos
    private final Map<String, Integer> indice; //Guarda el indice de cada nodo dado su nombre
    /* public Trafico(){
        ArrayList<String> texto= new ArrayList<>();

        System.out.println("Introduce la ruta del archivo con las carreteras:");
        Scanner s = new Scanner(System.in);
        texto=MyInput.leeFichero(s.next());
        cruces=texto.size();

        validos=convertirAMatriz(texto);
        coches=validos;  //Truco para fijar el tamaño de la matriz
        espera=validos;
        tiempo  = new double[cruces][cruces];
        nombres = new String[cruces];
        indice  = new HashMap<>();
        for (int i = 0; i < cruces; i++) {
            nombres[i] = "C" + (i + 1);
            indice.put(nombres[i], i);
        }
        
        for(int i=0; i<cruces; i++)
        {
            for(int j=0; j<cruces; j++){
                if (validos[i][j]==1){
                    System.out.println("Introduce los coches de la calle que sale del cruce " + (i+1) +" y llega hasta el cruce " + (j+1) +":");
                    coches[i][j]=s.nextInt();
                }
                else{
                    coches[i][j]=0;
                }
                recalcularTiempo(i, j);
            }
        }
    }
    */
    //CONSTRUCTOR
    public Trafico(String[][] tramosCiudad) //Recibe el String de lanzadorCamaras (cada cadena de carateres es un tramo distinto)
    {
        LinkedHashSet<String> set = new LinkedHashSet<>();
        for (String[] grupo : tramosCiudad){
            for (String t : grupo) {
                int g = t.indexOf('-'); //Encuentra el guión en la cadena de caracteres que separa los nodos dado un tramo
                if (g <= 0 || g >= t.length() - 1)
                    throw new IllegalArgumentException("Tramo mal formado: " + t);
                set.add(t.substring(0, g));
                set.add(t.substring(g + 1));
            }
        }
        //Obtenemos un conjunto sin duplicados de los distintos nodos
        nombres = set.toArray(new String[0]); //Convierte el Set a String[]
        cruces  = nombres.length;
        indice = new HashMap<>(); //Dado cada nodo, da la posicion del nodo en el array de nodos
        for (int i = 0; i < cruces; i++) indice.put(nombres[i], i);

        //Creamos tres matrices
        validos = new int[cruces][cruces];
        coches  = new int[cruces][cruces];
        tiempo  = new double[cruces][cruces];
        espera  = new int[cruces][cruces];
        //Rellenamos la matriz validos
        for (String[] grupo : tramosCiudad){
            for (String t : grupo) {
                int g = t.indexOf('-');
                int iu = indice.get(t.substring(0, g));
                int iv = indice.get(t.substring(g + 1));
                validos[iu][iv] = 1;
            }
        }
        //Inicializa el tiempo[i][j] 
        for (int i = 0; i < cruces; i++)
            for (int j = 0; j < cruces; j++)
                recalcularTiempo(i, j);
    }

    //Método que convierte líneas de texto de ristras de 0's y 1's en una matriz int[][]
    public static int[][] convertirAMatriz(ArrayList<String> lineas) {
        int[][] matriz = new int[lineas.size()][];
        for (int i = 0; i < lineas.size(); i++) {
            // Quita espacios, comas o puntos y coma, si los hay
            String fila = lineas.get(i).replaceAll("[\\s,;]", "");
            matriz[i] = new int[fila.length()];
            for (int j = 0; j < fila.length(); j++) {
                matriz[i][j] = fila.charAt(j) - '0'; // '0' -> 0, '1' -> 1
            }
        }

        return matriz;
    }
    //Método que imprime por pantalla la matriz de coches
    public void MostrarTrafico(){
        for(int i = 0; i< cruces; i++){
            for(int j = 0; j< cruces; j++){
                System.out.print(coches[i][j] + " ");
            }
            System.out.println();
        }
    }
    //Método que procesa los mensajes de la cámara y los usa para actualizar la matriz de coches
    public synchronized void actualizar(String mensaje) {
        try { //Comprueba que los mensajes obtenidos por la cámara son correctos (al menos se ha separado el mensaje en 3 partes y la primera parte del mensaje es CAMARA)
            String[] partes = mensaje.trim().split(";"); //Elimina espacios y separa el mensaje en varias partes a partir de ;
            if (partes.length < 3 || !partes[0].equals("CAMARA")) return;
            //Lee a partir del 3º dato (posición 2)
            for (int i = 2; i < partes.length; i++) {
                String[] dato = partes[i].split(":"); //Separa el tramo del numero de coches y lo guarda en dato
                setCoches(dato[0], Integer.parseInt(dato[1])); //Llama a setCoches y le dice que hay entre los cruces correspondientes los coches que han captado las camaras
            }
        } catch (Exception e) { //Si el mensaje UDP es incorrecto, salta una excepción
            System.out.println("Mensaje UDP invalido: " + mensaje);
        }
    }
    //Método que actualiza el número de coches en el tramo origen-destino y recalcula el coste BPR de esa arista.
    public synchronized void setCoches(String tramo, int n) {
        int g = tramo.indexOf('-'); //Guarda el índice del guión que hay en los tramos separando origen de destino
        if (g <= 0 || g >= tramo.length() - 1) return; //Valida que el guion esté en medio del string
        Integer i = indice.get(tramo.substring(0, g)); //Extrae el origen (desde el principio hasta el guion) y obtiene su indice
        Integer j = indice.get(tramo.substring(g + 1)); //Extrae el destino (desde después del guion hasta el final) y obtiene su indice
        if (i == null || j == null || validos[i][j] == 0) return; //Comprueba que el origen, destino y arista origen-destino existe
        coches[i][j] = Math.max(0, n); //Actualiza los coches
        recalcularTiempo(i, j); //Vuelve a calcular el tiempo del tramo
    }
    //Método que consulta los coches de un tramo, si el tramo no existe devuelve 0
    public synchronized int getCoches(String tramo) {
        int g = tramo.indexOf('-'); //Guarda la posición del guion que seapra origen de destino
        if (g <= 0 || g >= tramo.length() - 1) return 0; //Valida que el guion esté en medio del string
        Integer i = indice.get(tramo.substring(0, g)); //Extrae el origen (desde el principio hasta el guion) y obtiene su indice
        Integer j = indice.get(tramo.substring(g + 1)); //Extrae el destino (desde después del guion hasta el final) y obtiene su indice
        if (i == null || j == null) return 0; //Comrpueba que origen existe y destino existe, sino devuleve 0
        return coches[i][j]; //Devuelve el número de coches en ese tramo
    }
    
    //Método que elige qué calle de un cruce se pone en verde: la que tiene más coches + bonus de espera
    //Recibe los tramos que entran al cruce y devuelve el elegido (null si no hay ningún coche esperando)
    public synchronized String elegirVerde(String[] entrantes) {
        String verde = null;
        int maxPrioridad = 0;
        for (String tramo : entrantes) {
            int n = getCoches(tramo);
            int prioridad = n + getEspera(tramo);
            if (n > 0 && prioridad > maxPrioridad) { //En caso de empate se queda el primero
                maxPrioridad = prioridad;
                verde = tramo;
            }
        }
        //La calle que se abre pierde su bonus; las que se quedan cerradas con coches suman 1 (equivale a un coche)
        for (String tramo : entrantes) {
            int g = tramo.indexOf('-');
            int i = indice.get(tramo.substring(0, g));
            int j = indice.get(tramo.substring(g + 1));
            if (tramo.equals(verde)) espera[i][j] = 0;
            else if (coches[i][j] > 0) espera[i][j]++;
        }
        return verde;
    }
    //Método que consulta el bonus de espera de un tramo, si el tramo no existe devuelve 0
    public synchronized int getEspera(String tramo) {
        int g = tramo.indexOf('-');
        if (g <= 0 || g >= tramo.length() - 1) return 0;
        Integer i = indice.get(tramo.substring(0, g));
        Integer j = indice.get(tramo.substring(g + 1));
        if (i == null || j == null) return 0;
        return espera[i][j];
    }
    //Método que sirve para calcular el tiempo que se tarda en atravesar el arista que va de i a j, teniendo en cuenta los coches existentes en él
//Para calcularlo se usa el modelo BPR y se guarda en la matriz tiempo
    private void recalcularTiempo(int i, int j) {
        if (i == j) //Si el tramo es origen y desrtino el mismo nodo, el tiempo en llegar es 0 segundos
        {
            tiempo[i][j] = 0.0;
        } else if (validos[i][j] == 0) //Si la matriz validos indica que no hay camino de i a j (hay un 0 en validos[i][j]), el tiempo se asigna como infinito
        {
            tiempo[i][j] = INF;
        } else
        {
            double ocup = (double) coches[i][j] / CAPACIDAD; //grado de ocupacion de la calle
            tiempo[i][j] = TIEMPO_BASE * (1.0 + ALFA * Math.pow(ocup, BETA)); //Se calcula el tiempo usando la fórmula de la función BPR
        }
    }
    //Devuelve el nº de caminos de longitud k dados el origen y el destino
    public long numeroCaminos(String origen, String destino, int k) {
        Integer s = indice.get(origen); //Obtiene el índice donde está el origen
        Integer t = indice.get(destino); //Obtiene el índice donde está el destino
        if (s == null || t == null || k < 0) return 0L; //Si origen o destino no existen o k es negativo, devuelve 0
        return MatrizUtil.potenciaCaminos(validos, k)[s][t]; //Devuelve el resultado de llamar al método que calcula la potencia k de la matriz
    }
    //Método que calcula el camino más rápido entre dos cruces elevando la matriz de pesos a W^(n-1) en el semianillo (min,+) y reconstruye el camino con la matriz de saltos siguiente
    public synchronized Ruta rutaMasRapida(String origen, String destino, Set<String> atascados) {
        Integer s = indice.get(origen); //Obtiene el índice donde está el origen
        Integer t = indice.get(destino); //Obtiene el índice donde está el destino
        if (s == null || t == null) return null; //DEveulve null si origen o destino no existen
        if (s.equals(t)) return new Ruta(List.of(origen), List.of(), 0.0); //Caso trivial, si el origen=destino, devolvemos una ruta de un solo nodo 
        //(list.of(origen) (lista de un solo nodo)
        //List.of() sin tramos
        //De coste 0 segundos en llegar
        // Construimos la matriz W aplicando penalización si algún cruce destino está atascado
        double[][] w = new double[cruces][cruces];
        for (int i = 0; i < cruces; i++) {
            for (int j = 0; j < cruces; j++) {
                w[i][j] = tiempo[i][j]; //Copiamos tiempo en la matriz W
                if (w[i][j] < INF && i != j && atascados != null && atascados.contains(nombres[j]))
                //Añadimos penalizacion de tiempo en caso de que el arista exista w[i][j] < INF
                //En caso de que la entrada no esté en la diagonal (diagonal de tiempo es 0 porque no tardas nada en llegar de un nodo a sí mismo)
                //Si no hay atascos ya (atascados != null)
                //Si en atascados aparece el nombre de ese tramo atascados.contains(nombres[j])
                {

                    w[i][j] += PENALIZACION_ATASCO;
                }
            }
        }

        // Elevamos W^(n-1) en (min, +) y obtenemos la matriz de saltos 'siguiente' llamando a MatrizUtil.potenciaMinPlusConCamino 
        int[][] siguiente = new int[cruces][cruces];
        double[][] costes = MatrizUtil.potenciaMinPlusConCamino(w, cruces - 1, siguiente);
        //Ahora en costes tenemos el coste mínimo de i a j con menor o igual a n-1 aristas.
        //En siguiente[i][j]: primer salto desde i hacia j en el camino óptimo
        if (costes[s][t] == INF || siguiente[s][t] == -1) return null; //Validamos que hay camino, 
        //Si costes[s][t] == INF no hay camino
        //Si siguiente[s][t] == -1 no hay salto
        // Reconstruimos los nodos y tramos siguiendo 'siguiente' desde s hasta t
        List<String> nodos = new ArrayList<>();
        List<String> tramos = new ArrayList<>();
        int actual = s;
        nodos.add(nombres[actual]);

        while (actual != t) //Recuperamos la ruta hasta llegar al destino
        {
            int prox = siguiente[actual][t];
            tramos.add(nombres[actual] + "-" + nombres[prox]);
            nodos.add(nombres[prox]);
            actual = prox;
        }
        //devolvemos la ruta creada
        return new Ruta(nodos, tramos, costes[s][t]);
    }
}
