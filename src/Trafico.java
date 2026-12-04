import java.util.*;

public class Trafico {

    ArrayList<ArrayList<Boolean>> validos= new ArrayList<>();
    ArrayList<ArrayList<Integer>> coches= new ArrayList<>();
    ArrayList<ArrayList<Integer>> tiempo= new ArrayList<>();

    public Trafico(){
        System.out.println("Introduce el número de cruces que quieres controlar");
        Scanner s = new Scanner(System.in);
        int cruces = s.nextInt();
        System.out.println("Ahora, introduce uno por uno, los coches que hay inicialmente en cada calle: ");
        for(int i=0; i<cruces; i++){
            ArrayList<Integer> array= new ArrayList<Integer>();
            coches.add(array);
            for(int j=0; j<cruces; j++){
                if (i!=j){
                    System.out.println("Introduce los coches de la calle que sale del cruce " + (i+1) +" y llega hasta el cruce " + (j+1) +":");
                    array.add(s.nextInt());
                    coches.set(i, array);
                }
                else{
                    array.add(0);
                    coches.set(i, array);
                }
            }
        }
    }

    public void MostrarTrafico(){
        for(int i=0; i<coches.size(); i++){
            for(int j=0; j<coches.size(); j++){
                System.out.print(coches.get(i).get(j) + " ");
            }
            System.out.println();
        }
    }
}
