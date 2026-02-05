package Servidor;

import Tupla.Tupla;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.ArrayList;
import java.util.concurrent.Semaphore;

/**
 * Pre: ---
 * Post: Servidor de almacenamiento LINDA para tuplas de longitud 4-5.
 * Implementa PN (insertar), ReadN (leer) y RN (leer y eliminar) sobre memoria compartida.
 */
public class Servidor2 {
    // Puerto específico para el Servidor 2 (longitud 4-5)
    private static final int PUERTO = 5002;

    // Estructura de datos para almacenar las tuplas en memoria
    private static final ArrayList<Tupla> listaTuplas = new ArrayList<>();

    // Mutex para proteger la lista (sección crítica)
    private static final Semaphore mutex = new Semaphore(1);

    // Semáforo para "despertar" búsquedas bloqueantes cuando entra una tupla nueva
    private static final Semaphore hayNovedades = new Semaphore(0);

    /**
     * Pre: ---
     * Post: Inicia el servidor de almacenamiento 2 y gestiona peticiones de tuplas de longitud 4-5.
     */
    public static void main(String[] args) {
        try (ServerSocket serverSocket = new ServerSocket(PUERTO)) {
            System.out.println("Servidor de Almacenamiento 2 listo (Longitud 4-5) en puerto: " + PUERTO);

            while (true) {
                // El servidor se queda a la escucha de una conexión del ManejadorCliente
                Socket socketLinda = serverSocket.accept();
                new Thread(() -> atenderConexion(socketLinda)).start();
            }
        } catch (IOException e) {
            System.err.println("Error en el Servidor de Almacenamiento 2: " + e.getMessage());
        }
    }

    /**
     * Pre: socketLinda es una conexión entrante desde el ServidorLinda (router).
     * Post: Lee la petición, la procesa y devuelve una respuesta al router.
     */
    private static void atenderConexion(Socket socketLinda) {
        try (Socket s = socketLinda;
             DataInputStream in = new DataInputStream(s.getInputStream());
             DataOutputStream out = new DataOutputStream(s.getOutputStream())) {

            String mensaje = in.readUTF();
            System.out.println("Petición recibida (S2): " + mensaje);

            String respuesta = procesarPeticion(mensaje);
            out.writeUTF(respuesta);
            out.flush();

        } catch (IOException e) {
            System.err.println("Error atendiendo conexión en Servidor2: " + e.getMessage());
        }
    }

    /**
     * Pre: mensaje contiene "OPERACION, val1, val2..."
     * Post: Ejecuta la lógica de LINDA (PN, RN, ReadN) sobre la lista en memoria.
     * RN y ReadN son bloqueantes: si no hay coincidencia, esperan hasta que llegue alguna tupla nueva.
     */
    private static String procesarPeticion(String mensaje) {
        String[] partes = mensaje.split(",");
        String operacion = partes[0].trim().toUpperCase();

        // Extraemos los valores para reconstruir la Tupla
        String[] valores = new String[partes.length - 1];
        for (int i = 1; i < partes.length; i++) {
            valores[i - 1] = partes[i].trim();
        }

        Tupla tPeticion;
        try {
            tPeticion = new Tupla(valores);
        } catch (Exception e) {
            return "ERROR: Tupla inválida: " + e.getMessage();
        }

        // Validación de longitud para este servidor
        int len = tPeticion.getLongitud();
        if (len < 4 || len > 5) {
            return "ERROR: Este servidor solo acepta tuplas de longitud 4 o 5.";
        }

        switch (operacion) {
            case "PN":
                return postNote(tPeticion);
            case "RN":
                return removeNoteBloqueante(tPeticion);
            case "READN":
                return readNoteBloqueante(tPeticion);
            default:
                return "ERROR: Operación no reconocida por el almacenamiento.";
        }
    }

    /**
     * Pre: t es una tupla de longitud 4-5.
     * Post: Inserta la tupla en memoria y despierta a posibles lectores/borradores bloqueados.
     */
    private static String postNote(Tupla t) {
        try {
            mutex.acquire();
            try {
                listaTuplas.add(t);
            } finally {
                mutex.release();
            }

            // Avisamos de que hay algo nuevo (despierta a 1 hilo bloqueado)
            hayNovedades.release();
            return "OK: Tupla almacenada correctamente en Servidor 2.";
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return "ERROR: Interrupción en PN (Servidor2).";
        }
    }

    /**
     * Pre: patron es una tupla patrón de longitud 4-5.
     * Post: Espera hasta encontrar una tupla que encaje con el patrón y la devuelve SIN eliminarla.
     */
    private static String readNoteBloqueante(Tupla patron) {
        while (true) {
            try {
                mutex.acquire();
                try {
                    for (Tupla tAlmacenada : listaTuplas) {
                        if (patron.encajaCon(tAlmacenada)) {
                            return "READN_OK: Tupla encontrada: " + tAlmacenada.toString();
                        }
                    }
                } finally {
                    mutex.release();
                }

                // No hay coincidencia: bloqueamos hasta que llegue alguna tupla nueva
                hayNovedades.acquire();

            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return "ERROR: Interrupción en ReadN (Servidor2).";
            }
        }
    }

    /**
     * Pre: patron es una tupla patrón de longitud 4-5.
     * Post: Espera hasta encontrar una tupla que encaje con el patrón, la devuelve y la ELIMINA.
     */
    private static String removeNoteBloqueante(Tupla patron) {
        while (true) {
            try {
                mutex.acquire();
                try {
                    for (int i = 0; i < listaTuplas.size(); i++) {
                        Tupla tAlmacenada = listaTuplas.get(i);
                        if (patron.encajaCon(tAlmacenada)) {
                            listaTuplas.remove(i);
                            return "RN_OK: Tupla eliminada: " + tAlmacenada.toString();
                        }
                    }
                } finally {
                    mutex.release();
                }

                // No hay coincidencia: bloqueamos hasta que llegue alguna tupla nueva
                hayNovedades.acquire();

            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return "ERROR: Interrupción en RN (Servidor2).";
            }
        }
    }
}
