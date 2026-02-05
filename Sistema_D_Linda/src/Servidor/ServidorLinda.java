package Servidor;

import java.io.DataOutputStream;
import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;

/**
 * Pre: El servidor Linda está a la escucha de conexiones de clientes y lanza un
 * manejador por cada cliente.
 * Post: Clase que representa el servidor Linda.
 */
public class ServidorLinda extends Conexion {

    /**
     * Pre: ---
     * Post: Crea un servidor Linda y lo pone a la escucha de conexiones.
     */
    public ServidorLinda() throws IOException {
        super("servidor");
        System.out.println("Servidor iniciado");
    }

    /** Acepta conexiones y lanza un manejador por cliente. */
    public void startServer() {
        try {
            while (true) {
                System.out.println("Esperando...");
                socketCliente = serverSockets.accept();
                System.out.println("¡Nuevo cliente conectado! " + socketCliente.getInetAddress().getHostAddress());
                try {
                    // IMPORTANTE: usamos writeUTF porque el cliente usa DataInputStream.readUTF
                    DataOutputStream out = new DataOutputStream(socketCliente.getOutputStream());
                    out.writeUTF("Bienvenido al servidor Linda");
                    out.flush();
                } catch (IOException e) {
                    System.out.println("Error enviando bienvenida: " + e.getMessage());
                }
                // Crear y arrancar un hilo que gestione este cliente
                ManejadorCliente mc = new ManejadorCliente(socketCliente);
                mc.start();
            }
        } catch (Exception e) {
            System.out.println(e.getMessage());
        }
    }

    public static void main(String[] args){
        try{
            ServidorLinda servidor = new ServidorLinda();
            servidor.startServer();
        }
        catch(IOException e){
            System.out.println("Error al iniciar el servidor: " + e.getMessage());
        }
    }
}