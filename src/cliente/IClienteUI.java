package cliente;

import java.util.List;


public interface IClienteUI {

	String VOLVER = "__VOLVER__";
	int VOLVER_NUM = Integer.MIN_VALUE + 1;

	String pedirServidor();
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
	Accion leerAccion();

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
