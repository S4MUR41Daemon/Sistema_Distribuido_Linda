package Cliente;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import Servidor.Conexion;
import java.util.Scanner;


public class ClienteLinda extends Conexion{
    /**
     * Pre: ---
     * Post: Crea un cliente Linda que se conecta al servidor
     */
    public ClienteLinda() throws IOException {
        super("cliente");
    }

    /**
     * Pre: ---
     * Post: Inicia el cliente Linda, permitiendo al usuario enviar tuplas al servidor y leer su respuesta.
     */
    public static void main(String[] args) {
        try {
            // Creamos un cliente Linda
            ClienteLinda cliente = new ClienteLinda();

            // Iniciamos la comunicación con el servidor y un scanner que lea de teclado
            DataOutputStream salida = new DataOutputStream(cliente.socketCliente.getOutputStream());
            DataInputStream entradaServidor = new DataInputStream(cliente.socketCliente.getInputStream());
            Scanner scanner = new Scanner(System.in);

            // Leemos el mensaje de bienvenida (lo envía ServidorLinda al conectarnos)
            try {
                String bienvenida = entradaServidor.readUTF();
                System.out.println("Servidor: " + bienvenida);
            } catch (IOException e) {
                System.out.println("Aviso: no se pudo leer la bienvenida del servidor. (" + e.getMessage() + ")");
            }
            System.out.println("Cliente Linda iniciado. Escribe una tupla de 1 a 6 al servidor (escribe 'salir' para terminar):");

            // Bucle para enviar tuplas al servidor. Mientras no se escriba "salir", se envían las tuplas
            while (true) {
                // PN es PostNote, RN es ReadNote, ReadN es ReadNote
                System.out.println("Formato tupla: (operacion PN/RN/ReadN, valor1, valor2, ...). Ejemplo: PN, 5, 'Hola'");
                System.out.println("Escribe tu tupla:");
                String entrada = scanner.nextLine();
                salida.writeUTF(entrada);
                salida.flush();

                // Si el usuario escribe "salir", cerramos la conexión y salimos del bucle
                if (entrada.equalsIgnoreCase("salir")){
                    System.out.println("Cerrando cliente.");
                    cliente.socketCliente.close();
                    break;
                }

                // Leemos la respuesta del servidor principal (ServidorLinda)
                String respuesta = entradaServidor.readUTF();
                System.out.println("Respuesta: " + respuesta);
            }

        } catch (IOException e) {
            System.out.println("Error en la conexión del cliente: " + e.getMessage());
        }
    }
}
