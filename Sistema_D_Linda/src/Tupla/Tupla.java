package Tupla;

import java.io.Serializable;

/**
 * Pre: ---
 * Post: Representa una tupla LINDA de Strings con longitud variable (máximo 6).
 * Permite comprobar si un elemento es variable (?A..?Z) y si un patrón encaja con otra tupla.
 */
public class Tupla implements Serializable{
    private String elementos[];

    /**
     * Pre: elementos != null y su longitud debe ser <= 6.
     * Post: Crea una tupla con los elementos indicados.
     * Si supera 6 elementos, lanza IllegalArgumentException.
     */
    public Tupla(String[] elementos){
        if (elementos.length > 6){
            throw new IllegalArgumentException("Una tupla no puede tener más de 6 elementos");
        }
        this.elementos=elementos;
    }

    /**
     * Pre: indice está dentro del rango [0, longitud-1].
     * Post: Devuelve true si el elemento en esa posición es una variable del tipo ?X (X en A..Z).
     */
    public boolean esVariable(int indice){
        // Verifica si el elemento en la posición 'indice' es una variable
        String elemento = elementos[indice];
        if (elemento == null || elemento.length() != 2){
            return false;// Una variable debe tener exactamente 2 caracteres
        }
        boolean variable = elemento.charAt(0) == '?';// El primer carácter debe ser '?'
        char letra = elemento.charAt(1);
        boolean esMayuscula = letra >= 'A' && letra <= 'Z';// El segundo carácter debe ser una letra mayúscula
        return variable && esMayuscula;
    }

    /**
     * Pre: ---
     * Post: Devuelve la longitud de la tupla.
     */
    public int getLongitud(){
        return elementos.length;
    }

    /**
     * Pre: indice está dentro del rango [0, longitud-1].
     * Post: Devuelve el elemento de la tupla en la posición indicada.
     */
    public String getElemento(int indice){
        return elementos[indice];
    }

    /**
     * Pre: otra != null.
     * Post: Devuelve true si ESTA tupla (usada como patrón) encaja con 'otra'.
     * Regla: si en el patrón hay variable (?X), acepta cualquier valor en esa posición.
     */
    public boolean encajaCon(Tupla otra) {
        // 1. Las longitudes deben ser iguales
        if (this.getLongitud() != otra.getLongitud()) {
            return false;
        }

        // 2. Comprobar elemento por elemento
        for (int i = 0; i < this.getLongitud(); i++) {
            String miElemento = this.getElemento(i);
            String otroElemento = otra.getElemento(i);

            // Si este elemento es una variable (?X), ignoramos la comparación y seguimos
            if (this.esVariable(i)) {
                continue;
            }

            // Si no es variable, los textos deben ser exactamente iguales
            if (!miElemento.equals(otroElemento)) {
                return false;
            }
        }
        return true;
    }
}