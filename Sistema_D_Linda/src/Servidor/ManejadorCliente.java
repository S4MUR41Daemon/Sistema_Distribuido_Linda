package Servidor;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.net.Socket;
import Tupla.Tupla;

/**
 * Pre: ---
 * Post: Atiende a un cliente conectado al ServidorLinda en un hilo independiente.
 * Recibe mensajes, los valida, y los enruta al servidor de almacenamiento correcto (Servidor1/2/3).
 */
public class ManejadorCliente extends Thread {
    private final Socket socket;

    /**
     * Pre: socket es una conexión ya aceptada por el servidor principal (ServidorLinda).
     * Post: Crea un manejador que atenderá a este cliente en un hilo independiente.
     */
    public ManejadorCliente(Socket socket) {
        this.socket = socket;
    }

    @Override
    public void run() {
        try (DataInputStream in = new DataInputStream(socket.getInputStream());
             DataOutputStream out = new DataOutputStream(socket.getOutputStream())) {

            String mensaje;
            while (true){
                mensaje = in.readUTF();
                System.out.println("Mensaje recibido del cliente: " + mensaje);

                if (mensaje.equalsIgnoreCase("salir")){
                    System.out.println("Cliente desconectado.");
                    break;
                }

                // Procesamos y enrutamos. Pasamos el 'out' para poder responder al cliente desde dentro
                procesarYEnrutar(mensaje, out);
            }

        } catch (IOException e) {
            System.out.println("Error en manejador de cliente: " + e.getMessage());
        } finally {
            try {
                socket.close();
            } catch (IOException ignored) {}
        }
    }

    /**
     * Pre: una tupla con el formato "operacion, valor1, valor2, ..."
     * Post: procesa la tupla según la operación que hemos indicado (PN, RN, ReadN).
     * También enruta la tupla al servidor correspondiente según el número de valores.
     */
    public void procesarYEnrutar(String mensajeBruto, DataOutputStream respuestaCliente) throws IOException {
        mensajeBruto = mensajeBruto.trim();
        String[] partes = mensajeBruto.split(",");

        if (partes.length < 2) {
            respuestaCliente.writeUTF("Error: Formato incorrecto. Debe ser 'OP, val1, ...'");
            return;
        }

        String operacion = partes[0].trim().toUpperCase();

        // Extraemos los valores para crear el objeto Tupla
        String[] valoresArray = new String[partes.length - 1];
        for (int i = 1; i < partes.length; i++) {
            valoresArray[i - 1] = partes[i].trim();
        }

        try {
            // PASO B: Creamos el objeto Tupla de tu amigo
            // Esto validará automáticamente que no tenga más de 6 elementos
            Tupla tuplaObjeto = new Tupla(valoresArray);
            int longitud = tuplaObjeto.getLongitud();
            int puertoDestino;

            // Decidimos el puerto basándonos en la longitud de la tupla
            if (longitud >= 1 && longitud <= 3) {
                System.out.println("Enrutando a Servidor 1 (Longitud: " + longitud + ")");
                puertoDestino = 5001;
            } else if (longitud >= 4 && longitud <= 5) {
                System.out.println("Enrutando a Servidor 2 (Longitud: " + longitud + ")");
                puertoDestino = 5002;
            } else if (longitud < 1 || longitud > 6) {
                throw new IllegalArgumentException("La tupla debe tener entre 1 y 6 elementos.");
            } else {
                System.out.println("Enrutando a Servidor 3 (Longitud: " + longitud + ")");
                puertoDestino = 5003;
            }

            // Centralizamos la llamada. Da igual si es PN, RN o ReadN,
            // el manejador simplemente reenvía la petición.
            String respuestaDeAlmacenamiento = comunicarConAlmacenamiento(puertoDestino, operacion, mensajeBruto);

            // Enviamos la respuesta final al cliente
            respuestaCliente.writeUTF(respuestaDeAlmacenamiento);
            respuestaCliente.flush();

        } catch (IllegalArgumentException e) {
            respuestaCliente.writeUTF("Error: " + e.getMessage());
            respuestaCliente.flush();
        }
    }

    /**
     * Pre: puerto es el puerto del servidor de almacenamiento (5001/5002/5003).
     * Post: Se conecta al servidor de almacenamiento final, le envía la petición original y devuelve su respuesta.
     * Si el puerto es el del Servidor1 (5001) y el primario falla, intenta automáticamente con la réplica.
     */
    private String comunicarConAlmacenamiento(int puerto, String op, String mensajeOriginal) {
        final String host = "127.0.0.1";
        final int PUERTO_REPLICA_SERVIDOR1 = 6001;

        // Intento 1: servidor destino
        try {
            return enviarYRecibir(host, puerto, mensajeOriginal);
        } catch (IOException e) {
            // Si cae el servidor 1, probamos con la réplica
            if (puerto == 5001) {
                try {
                    return "AVISO: Servidor1 primario no disponible. Usando réplica. -> "
                            + enviarYRecibir(host, PUERTO_REPLICA_SERVIDOR1, mensajeOriginal);
                } catch (IOException ex) {
                    return "ERROR: No se pudo contactar ni con Servidor1 ni con su réplica. ("
                            + e.getMessage() + " / " + ex.getMessage() + ")";
                }
            }
            return "ERROR: No se pudo contactar con el servidor de almacenamiento en puerto " + puerto + ". (" + e.getMessage() + ")";
        }
    }

    /**
     * Pre: host y puerto apuntan a un servidor de almacenamiento que entiende el protocolo UTF (DataInput/OutputStream).
     * Post: Envía el mensaje en UTF y devuelve la respuesta en UTF.
     */
    private String enviarYRecibir(String host, int puerto, String mensajeOriginal) throws IOException {
        try (Socket s = new Socket(host, puerto);
             DataOutputStream out = new DataOutputStream(s.getOutputStream());
             DataInputStream in = new DataInputStream(s.getInputStream())) {
            out.writeUTF(mensajeOriginal);
            out.flush();
            return in.readUTF();
        }
    }
}