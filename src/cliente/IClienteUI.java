package cliente;

import java.util.List;

/**
 * Contrato de la interfaz: solo muestra lo que le manda el nucleo (ClienteJuego)
 * y devuelve lo que hace el usuario. No contiene logica de juego.
 * Los metodos mostrar... / jugador... / cambioFase / finPartida / desconectado
 * se invocan desde el hilo lector de la conexion.
 */
public interface IClienteUI {

	// ---- Entrada: bloquean hasta que el usuario responde; null = el usuario cerro la entrada ----
	String pedirServidor();
	boolean crearSala();
	void mostrarSalas(List<String> salas);
	String pedirIdSala();
	String pedirNombreSala();
	int pedirNumeroMaximo(int min);
	int pedirNumeroLobos(int max);
	int pedirNumeroBrujas(int max);
	int pedirNumeroVidentes(int max);
	String pedirNick();
	/** Devuelve la siguiente accion del usuario. Lo que solo afecta a la interfaz (ayuda, comandos erroneos) lo resuelve ella misma. */
	Accion leerAccion();

	// ---- Salida ----
	void mostrarAviso(String texto);
	void mostrarBienvenida(String nick, boolean anfitrion);
	void mostrarSala(List<String> jugadores);
	void jugadorEntro(String nick);
	void jugadorSalio(String nick);
	void mostrarRol(String rol, List<String> companeros);
	void cambioFase(String fase);
	void mostrarVivos(List<String> vivos);
	void mostrarChat(String canal, String autor, String texto);
	void jugadorMuerto(String nick, String causa, String rol);
	void mostrarVision(String nick, String rol);
	void mostrarInfo(String texto);
	void mostrarError(String codigo, String texto);
	void finPartida(String ganador, List<String> roles);
	void desconectado(String motivo);
	void jugadorRevivio(String nick);
}