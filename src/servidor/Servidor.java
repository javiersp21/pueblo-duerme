package servidor;

import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;

import comun.Protocolo;

/**
 * Acepta conexiones y crea un hilo (ConexionCliente) por cada cliente
 *
 */
public class Servidor {

	private final int puerto;
	private final GestorSalas gestor = new GestorSalas();

	public Servidor(int puerto) {
		this.puerto = puerto;
	}

	public static void main(String[] args) {
		int puerto = Protocolo.PUERTO_POR_DEFECTO;
		if (args.length > 0) {
			try {
				puerto = Integer.parseInt(args[0]);
			} catch (NumberFormatException e) {
				System.err.println("Puerto no válido: " + args[0]);
				return;
			}
		}
		new Servidor(puerto).iniciar();
	}

	public void iniciar() {
		try (ServerSocket servidor = new ServerSocket(puerto)) {
			System.out.println("[Servidor] Escuchando en el puerto " + puerto);
			while (true) {
				Socket socket = servidor.accept();
				System.out.println("[Servidor] Nueva conexion desde " + socket.getRemoteSocketAddress());
				try {
					new Thread(new ConexionCliente(socket, gestor)).start();
				} catch (IOException e) {
					System.err.println("[Servidor] Error al atender la conexion: " + e.getMessage());
					try {
						socket.close();
					} catch (IOException ignorada) {
					}
				}
			}
		} catch (IOException e) {
			System.err.println("[Servidor] Error en el servidor: " + e.getMessage());
		}
	}
}
