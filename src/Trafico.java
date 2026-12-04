import java.util.*;
import Entrada.MyInput;

public class Trafico {

    int[][] validos;
    int[][] coches;
    int[][] tiempo;
    int cruces;

    public Trafico(){
        ArrayList<String> texto= new ArrayList<>();

        System.out.println("Introduce la ruta del archivo con las carreteras:");
        Scanner s = new Scanner(System.in);
        texto=MyInput.leeFichero(s.next());
        cruces=texto.size();

        validos=convertirAMatriz(texto);
        coches=validos;  //Truco para fijar el tamaño de la matriz

        for(int i=0; i<cruces; i++){
            for(int j=0; j<cruces; j++){
                if (validos[i][j]==1){
                    System.out.println("Introduce los coches de la calle que sale del cruce " + (i+1) +" y llega hasta el cruce " + (j+1) +":");
                    coches[i][j]=s.nextInt();
                }
                else{
                    coches[i][j]=0;
                }
            }
        }

    }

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

    public void MostrarTrafico(){
        for(int i = 0; i< cruces; i++){
            for(int j = 0; j< cruces; j++){
                System.out.print(coches[i][j] + " ");
            }
            System.out.println();
        }
    }
}
