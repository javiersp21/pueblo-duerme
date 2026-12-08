package pruebas;

import static pruebas.PruebasServidor.anotar;
import static pruebas.PruebasServidor.porRol;
import static pruebas.PruebasServidor.repartir;
import static pruebas.PruebasServidor.todos;
import static pruebas.PruebasServidor.ver;

import java.util.ArrayList;
import java.util.List;

import pruebas.PruebasServidor.Cliente;

/** Segunda tanda: casos que no cubre PruebasServidor. Con el servidor arrancado. Tarda unos 2 minutos. */
public class PruebasCasos {

	static void pide(Cliente c, String orden, String caso, String respuesta) throws InterruptedException {
		c.enviar(orden);
		ver(caso, c, respuesta);
	}

	static void limpiar(List<Cliente> cs) throws InterruptedException {
		Thread.sleep(500);
		for (Cliente c : cs) c.cola.clear();
	}

	public static void main(String[] args) throws Exception {
		if (args.length > 0) PruebasServidor.host = args[0];
		if (args.length > 1) PruebasServidor.puerto = Integer.parseInt(args[1]);

		System.out.println("--- ANTES DE ENTRAR EN UNA SALA ---");
		List<Cliente> cs = new ArrayList<>();
		for (int i = 1; i <= 7; i++) cs.add(new Cliente("j" + i));
		Cliente host = cs.get(0), otro = cs.get(1);
		pide(host, "EMPEZAR", "Orden sin estar en una sala", "ERROR|NO_UNIDO");
		pide(host, "CREARSALA|Mala|3|1|0|0", "Crear con pocos jugadores", "ERROR|CONFIG_INVALIDA");
		pide(host, "CREARSALA|Mala|5", "Crear con datos incompletos", "ERROR|CONFIG_INVALIDA");
		host.enviar("CREARSALA|Casos|7|2|1|1|0|0|8|5|8");
		String[] creada = ver("Crear sala de 7 con 2 lobos", host, "SALACREADA|").split("\\|");
		if (creada.length < 2) System.exit(1);
		String id = creada[1];
		pide(otro, "UNIRSE|" + id + "|j2", "No se entra antes que el creador", "ERROR|SALA_NO_EXISTE");
		pide(host, "CREARSALA|Otra|5|1|0|0", "No se crean dos salas a la vez", "ERROR|NO_PERMITIDO");
		for (Cliente c : cs) pide(c, "UNIRSE|" + id + "|" + c.nick, "Entra " + c.nick, "BIENVENIDA|");

		System.out.println("--- LOBBY ---");
		pide(host, "UNIRSE|" + id + "|repetido", "Unirse estando ya dentro", "ERROR|NO_PERMITIDO");
		pide(host, "BAILAR", "Comando desconocido", "ERROR|COMANDO_DESCONOCIDO");
		host.enviar("CHAT|hola");
		ver("Chat en el lobby", otro, "CHAT|TODOS|j1|hola");
		pide(otro, "EDITARSALA|X|7|2|1|1", "Solo edita el anfitrion", "ERROR|NO_ANFITRION");
		pide(host, "EDITARSALA|X|6|1|1|1", "Aforo menor que los presentes", "ERROR|CONFIG_INVALIDA");

		System.out.println("--- PARTIDA CON 2 LOBOS ---");
		host.enviar("EMPEZAR");
		repartir(cs);
		Cliente l1 = porRol(cs, "LOBO", 0), l2 = porRol(cs, "LOBO", 1);
		Cliente bruja = porRol(cs, "BRUJA", 0), vid = porRol(cs, "VIDENTE", 0);
		Cliente a1 = porRol(cs, "ALDEANO", 0), a2 = porRol(cs, "ALDEANO", 1), a3 = porRol(cs, "ALDEANO", 2);

		todos(cs, "FASE|NOCHE");
		pide(host, "EMPEZAR", "Empezar con partida en curso", "ERROR|PARTIDA_EN_CURSO");
		pide(host, "EDITARSALA|X|7|2|1|1", "Editar con partida en curso", "ERROR|PARTIDA_EN_CURSO");
		l1.enviar("CHAT|auu");
		ver("El otro lobo lee el chat", l2, "CHAT|LOBOS|" + l1.nick);
		anotar("Los demas no leen a los lobos", a1.esperar("CHAT|LOBOS", 1) == null, "lo ha recibido");
		pide(l1, "MATAR|" + l2.nick, "Lobo no mata a un companero", "ERROR|JUGADOR_NO_VALIDO");
		pide(l1, "MATAR|" + l1.nick, "Lobo no se mata a si mismo", "ERROR|JUGADOR_NO_VALIDO");
		pide(l1, "MATAR|nadie", "Objetivo inexistente", "ERROR|JUGADOR_NO_VALIDO");
		pide(l1, "VOTAR|" + a1.nick, "Votar de noche", "ERROR|FUERA_DE_FASE");
		pide(a1, "VER|" + l1.nick, "Solo la vidente consulta", "ERROR|NO_PERMITIDO");
		pide(a1, "SALVAR|" + a1.nick, "Solo la bruja salva", "ERROR|NO_PERMITIDO");
		pide(vid, "VER|" + vid.nick, "La vidente no se consulta a si misma", "ERROR|JUGADOR_NO_VALIDO");
		pide(vid, "VER|" + a1.nick, "Consulta valida", "VISION|" + a1.nick + "|ALDEANO");
		pide(vid, "VER|" + a2.nick, "Una consulta por noche", "ERROR|NO_PERMITIDO");
		pide(bruja, "MATAR|" + bruja.nick, "La bruja no se mata a si misma", "ERROR|JUGADOR_NO_VALIDO");
		pide(bruja, "SALVAR|" + bruja.nick, "La bruja se salva a si misma", "BRUJA_SAL");
		pide(bruja, "MATAR|" + a1.nick, "No salva y mata la misma noche", "ERROR|NO_PERMITIDO");
		l1.enviar("MATAR|" + bruja.nick);
		l2.enviar("MATAR|" + bruja.nick);
		pide(l1, "MATAR|" + a1.nick, "Un lobo no cambia su eleccion", "ERROR|NO_PERMITIDO");
		ver("La bruja sobrevive", a1, "SIN_MUERTE|NOCHE");

		todos(cs, "FASE|DEBATE");
		pide(l1, "MATAR|" + a1.nick, "Matar de dia", "ERROR|FUERA_DE_FASE");
		pide(a1, "VOTAR|" + l1.nick, "Votar durante el debate", "ERROR|FUERA_DE_FASE");

		todos(cs, "FASE|VOTACION");
		vid.cola.clear();
		pide(a1, "VOTAR|" + a1.nick, "Votarse a si mismo", "ERROR|JUGADOR_NO_VALIDO");
		pide(a1, "VOTAR|nadie", "Votar a quien no existe", "ERROR|JUGADOR_NO_VALIDO");
		a1.enviar("VOTAR|" + l1.nick);
		l1.enviar("VOTAR|" + a1.nick);
		pide(l1, "PASAR", "Un voto por jugador", "ERROR|NO_PERMITIDO");
		boolean votoVisto = false;
		String linea;
		while ((linea = vid.cola.poll(15, java.util.concurrent.TimeUnit.SECONDS)) != null && !linea.startsWith("SIN_MUERTE")) {
			if (linea.startsWith("VOTO|")) votoVisto = true;
		}
		anotar("Empate entre jugadores: no muere nadie", "SIN_MUERTE|VOTO".equals(linea), "llego: " + linea);
		anotar("Voto secreto: no se difunde", !votoVisto, "se ha visto un VOTO");

		todos(cs, "FASE|NOCHE");
		l1.enviar("MATAR|" + a1.nick);
		l2.enviar("MATAR|" + a2.nick);
		String muerte = ver("Empate de lobos: muere uno al azar", vid, "MUERTO|");
		Cliente muerto = muerte.contains("|" + a1.nick + "|") ? a1 : a2;
		anotar("Rol oculto al morir", muerte.equals("MUERTO|" + muerto.nick + "|NOCHE"), muerte);
		anotar("Solo muere uno", vid.esperar("MUERTO|", 1) == null, "ha muerto otro");
		Cliente superviviente = muerto == a1 ? a2 : a1;

		todos(cs, "FASE|VOTACION");
		pide(a3, "VOTAR|" + muerto.nick, "Votar a un muerto", "ERROR|JUGADOR_NO_VALIDO");
		a3.enviar("VOTAR|" + l1.nick);
		vid.enviar("PASAR");
		ver("Empate con pasar: no muere nadie", a3, "SIN_MUERTE|VOTO");

		todos(cs, "FASE|NOCHE");
		pide(vid, "VER|" + muerto.nick, "Consultar a un muerto", "ERROR|JUGADOR_NO_VALIDO");
		ver("Nadie actua de noche: no muere nadie", a3, "SIN_MUERTE|NOCHE");
		todos(cs, "FASE|VOTACION");
		ver("Nadie vota: no muere nadie", a3, "SIN_MUERTE|VOTO");

		todos(cs, "FASE|NOCHE");
		l1.enviar("MATAR|" + a3.nick);
		bruja.enviar("MATAR|" + superviviente.nick);
		ver("Los lobos ganan tras la noche", vid, "FIN|LOBOS|");
		limpiar(cs);

		System.out.println("--- SEGUNDA PARTIDA: DESCONEXION BRUSCA ---");
		host.enviar("EMPEZAR");
		repartir(cs);
		todos(cs, "FASE|NOCHE");
		l1 = porRol(cs, "LOBO", 0);
		l2 = porRol(cs, "LOBO", 1);
		Cliente testigo = porRol(cs, "VIDENTE", 0);
		l1.s.close();
		ver("Corte de conexion: cuenta como muerto", testigo, "MUERTO|" + l1.nick + "|DESCONECTADO");
		l2.enviar("SALIR");
		ver("SALIR en partida: cuenta como muerto", testigo, "MUERTO|" + l2.nick + "|DESCONECTADO");
		ver("Sin lobos gana el pueblo", testigo, "FIN|PUEBLO|");
		cs.remove(l1);
		cs.remove(l2);
		limpiar(cs);

		System.out.println("--- CIERRE DE LA SALA ---");
		for (Cliente c : cs) pide(c, "SALIR_SALA", c.nick + " sale", "SALIR_SALA");
		pide(cs.get(0), "UNIRSE|" + id + "|ultimo", "La sala vacia se elimina", "ERROR|SALA_NO_EXISTE");

		System.out.println("\nRESULTADO: " + PruebasServidor.correctas + " correctas, " + PruebasServidor.fallos + " fallos");
		System.exit(PruebasServidor.fallos == 0 ? 0 : 1);
	}
}
