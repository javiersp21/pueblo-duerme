package cliente;

public class Accion {
	public enum Tipo { EMPEZAR, EDITAR, CHAT, VOTAR, MATAR, VER, SALIR, SALVAR, PASAR, SALIR_SALA }
	private final Tipo tipo;
	private final String argumento;

	public Accion(Tipo tipo) {
		this(tipo, "");
	}

	public Accion(Tipo tipo, String argumento) {
		this.tipo = tipo;
		this.argumento = argumento;
	}

	public Tipo getTipo() { return tipo; }
	public String getArgumento() { return argumento; }
}