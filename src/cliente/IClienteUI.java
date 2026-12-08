package cliente;

import java.util.List;

/**
 * Contrato de la interfaz: solo muestra lo que le manda el nucleo (Listener)
 * y devuelve lo que hace el usuario. No contiene logica de juego.
 * Los metodos mostrar... / jugador... / cambioFase / finPartida / desconectado
 * se invocan desde el hilo lector de la conexion.
 */
public interface IClienteUI {

	/** Valor especial devuelto por metodos de entrada para volver al paso anterior. */
	String VOLVER = "__VOLVER__";
	/** Valor especial devuelto por peticiones numericas para volver al paso anterior. */
	int VOLVER_NUM = Integer.MIN_VALUE + 1;

	// ---- Entrada: bloquean hasta que el usuario responde; null = el usuario cerro la entrada ----
	String pedirServidor();
	/** @return Boolean.TRUE = crear sala, Boolean.FALSE = unirse a sala, null = cancelar/salir. */
	Boolean crearSala();
	void mostrarSalas(List<String> salas);
	String pedirIdSala();
	String pedirNombreSala();
	int pedirNumeroMaximo(int min, int max);
	int pedirNumeroLobos(int max);
	int pedirNumeroBrujas(int max);
	int pedirNumeroVidentes(int max);
	List<String> pedirOpcionesAvanzadas();
	String pedirNick(boolean puedeVolver);
	/** Devuelve la siguiente accion del usuario. Lo que solo afecta a la interfaz (ayuda, comandos erroneos) lo resuelve ella misma. */
	Accion leerAccion();

	// ---- Salida ----
	void mostrarAviso(String texto);
	void sinMuerte(String causa);
	void mostrarBienvenida(String nick, boolean anfitrion);
	void mostrarConfig(List<String> config);
	void cambioAnfitrion(String nuevoAnfitrion, boolean eresTu);
	void mostrarSala(List<String> jugadores);
	void jugadorEntro(String nick);
	void jugadorSalio(String nick);
	void mostrarRol(String rol, List<String> companeros);
	void cambioFase(String fase, int segundos);
	void mostrarVivos(List<String> vivos);
	void mostrarVoto(String votante, String elegido);
	void mostrarChat(String canal, String autor, String texto);
	void jugadorMuerto(String nick, String causa, String rol);
	void mostrarVision(String nick, String rol);
	void mostrarInfo(String texto);
	void mostrarError(String codigo, String texto);
	void finPartida(String ganador, List<String> roles);
	void desconectado(String motivo);
	default void cerrarInterfaz() { }
	default void salidaDeSala() { }
}
