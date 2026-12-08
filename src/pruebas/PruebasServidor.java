package pruebas;

import java.io.*;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.*;

/** Pruebas funcionales del servidor. Con el servidor arrancado: java PruebasServidor [host] [puerto] */
public class PruebasServidor {

	static String host = "localhost";
	static int puerto = 5000;
	static int correctas = 0, fallos = 0;

	static class Cliente {
		final String nick;
		final Socket s;
		final PrintWriter out;
		final BlockingQueue<String> cola = new LinkedBlockingQueue<>();
		String rol = "";

		Cliente(String nick) throws IOException {
			this.nick = nick;
			s = new Socket(host, puerto);
			out = new PrintWriter(new OutputStreamWriter(s.getOutputStream(), StandardCharsets.UTF_8), true);
			BufferedReader in = new BufferedReader(new InputStreamReader(s.getInputStream(), StandardCharsets.UTF_8));
			Thread t = new Thread(() -> {
				try {
					String l;
					while ((l = in.readLine()) != null) cola.add(l);
				} catch (IOException e) {
					// conexion cerrada
				}
			});
			t.setDaemon(true);
			t.start();
		}

		void enviar(String linea) { out.println(linea); }

		/** Primera linea que empiece por el prefijo (descarta las anteriores), o null. */
		String esperar(String prefijo, int segundos) throws InterruptedException {
			long fin = System.currentTimeMillis() + segundos * 1000L;
			long resto;
			while ((resto = fin - System.currentTimeMillis()) > 0) {
				String l = cola.poll(resto, TimeUnit.MILLISECONDS);
				if (l != null && l.startsWith(prefijo)) return l;
			}
			return null;
		}
	}

	static String ver(String caso, Cliente c, String prefijo) throws InterruptedException {
		String l = c.esperar(prefijo, 15);
		anotar(caso, l != null, c.nick + " no recibio " + prefijo);
		return l == null ? "" : l;
	}

	static void anotar(String caso, boolean ok, String detalle) {
		if (ok) correctas++; else fallos++;
		System.out.println((ok ? "[OK]    " : "[FALLO] ") + caso + (ok ? "" : "  -> " + detalle));
	}

	static Cliente porRol(List<Cliente> cs, String rol, int n) {
		for (Cliente c : cs) if (c.rol.equals(rol) && n-- == 0) return c;
		throw new IllegalStateException("No se repartio el rol " + rol);
	}

	static void todos(List<Cliente> cs, String prefijo) throws InterruptedException {
		for (Cliente c : cs) {
			if (c.esperar(prefijo, 15) == null) anotar(prefijo, false, c.nick + " no lo recibio");
		}
	}

	static void repartir(List<Cliente> cs) throws InterruptedException {
		for (Cliente c : cs) {
			String[] p = ver("Rol recibido por " + c.nick, c, "ROL|").split("\\|");
			c.rol = p.length > 1 ? p[1] : "";
		}
	}

	public static void main(String[] args) throws Exception {
		if (args.length > 0) host = args[0];
		if (args.length > 1) puerto = Integer.parseInt(args[1]);

		System.out.println("--- SALA Y LOBBY ---");
		List<Cliente> cs = new ArrayList<>();
		for (String n : new String[] { "ana", "beto", "caro", "dani", "eva" }) cs.add(new Cliente(n));
		Cliente ana = cs.get(0), beto = cs.get(1);

		ana.enviar("CREARSALA|Pruebas|5|1|1|1|1|1|5|5|8");
		String[] creada = ver("Crear sala", ana, "SALACREADA|").split("\\|");
		if (creada.length < 2) { System.out.println("No se puede continuar"); System.exit(1); }
		String id = creada[1];
		ana.enviar("UNIRSE|" + id + "|ana");
		ver("El creador es anfitrion", ana, "BIENVENIDA|ana|1");

		beto.enviar("SALAS");
		String listado = beto.esperar("SALAS", 5);
		anotar("La sala aparece en el listado", listado != null && listado.contains("|Pruebas|1|5|ESPERANDO"), "listado: " + listado);
		beto.enviar("UNIRSE|9999|beto");
		ver("Sala inexistente", beto, "ERROR|SALA_NO_EXISTE");
		beto.enviar("UNIRSE|" + id + "|con espacios");
		ver("Nick invalido", beto, "ERROR|NICK_INVALIDO");
		beto.enviar("UNIRSE|" + id + "|ANA");
		ver("Nick repetido", beto, "ERROR|NICK_EN_USO");
		beto.enviar("UNIRSE|" + id + "|beto");
		ver("Unirse tras los errores", beto, "BIENVENIDA|beto|0");
		ver("El resto ve la entrada", ana, "ENTRO|beto");
		beto.enviar("EMPEZAR");
		ver("Solo empieza el anfitrion", beto, "ERROR|NO_ANFITRION");
		ana.enviar("EMPEZAR");
		ver("Faltan jugadores", ana, "ERROR|FALTAN_JUGADORES");
		ana.enviar("VOTAR|beto");
		ver("Votar antes de empezar", ana, "ERROR|FUERA_DE_FASE");

		ana.enviar("SALIR_SALA");
		ver("Salir de la sala", ana, "SALIR_SALA");
		ver("El anfitrion pasa al siguiente", beto, "ANFITRION|beto");
		ana.enviar("UNIRSE|" + id + "|ana");
		ver("Volver a entrar sin reconectar", ana, "BIENVENIDA|ana|0");

		for (Cliente c : cs.subList(2, 5)) {
			c.enviar("UNIRSE|" + id + "|" + c.nick);
			ver("Entra " + c.nick, c, "BIENVENIDA|");
		}
		Cliente extra = new Cliente("extra");
		extra.enviar("UNIRSE|" + id + "|extra");
		ver("Sala llena", extra, "ERROR|SALA_LLENA");
		beto.enviar("EDITARSALA|Pruebas2|5|1|1|1|1|1|5|5|8");
		ver("Editar sala", ana, "CONFIG|Pruebas2|");
		beto.enviar("EDITARSALA|Pruebas2|5|4|1|1");
		ver("Configuracion invalida", beto, "ERROR|CONFIG_INVALIDA");

		System.out.println("--- PARTIDA 1: gana el pueblo ---");
		beto.enviar("EMPEZAR");
		repartir(cs);
		extra.enviar("UNIRSE|" + id + "|extra");
		ver("Unirse con partida en curso", extra, "ERROR|PARTIDA_EN_CURSO");
		Cliente lobo = porRol(cs, "LOBO", 0), bruja = porRol(cs, "BRUJA", 0), vidente = porRol(cs, "VIDENTE", 0);
		Cliente a1 = porRol(cs, "ALDEANO", 0), a2 = porRol(cs, "ALDEANO", 1);

		todos(cs, "FASE|NOCHE");
		a1.enviar("CHAT|hola");
		ver("Un aldeano no habla de noche", a1, "ERROR|NO_PERMITIDO");
		a1.enviar("MATAR|" + lobo.nick);
		ver("Un aldeano no puede matar", a1, "ERROR|NO_PERMITIDO");
		lobo.enviar("CHAT|auu");
		ver("Chat de lobos", lobo, "CHAT|LOBOS|");
		lobo.enviar("MATAR|" + a1.nick);
		bruja.enviar("SALVAR|" + a1.nick);
		ver("La bruja salva", bruja, "BRUJA_SAL");
		vidente.enviar("VER|" + lobo.nick);
		ver("La vidente ve el rol", vidente, "VISION|" + lobo.nick + "|LOBO");
		ver("Salvado: no muere nadie", a2, "SIN_MUERTE|NOCHE");

		todos(cs, "FASE|DEBATE");
		a1.enviar("CHAT|buenos dias");
		ver("Chat de dia", a2, "CHAT|TODOS|" + a1.nick);

		todos(cs, "FASE|VOTACION");
		for (Cliente c : cs) c.enviar("PASAR");
		ver("Todos pasan: no muere nadie", a2, "SIN_MUERTE|VOTO");

		todos(cs, "FASE|NOCHE");
		lobo.enviar("MATAR|" + a1.nick);
		bruja.enviar("SALVAR|" + bruja.nick);
		ver("La bruja solo salva una vez", bruja, "ERROR|NO_PERMITIDO");
		bruja.enviar("MATAR|" + a2.nick);
		ver("La bruja mata", bruja, "BRUJA_MAT");
		ver("Muere la victima del lobo", vidente, "MUERTO|" + a1.nick + "|NOCHE|ALDEANO");
		ver("Muere la victima de la bruja", vidente, "MUERTO|" + a2.nick + "|NOCHE|ALDEANO");

		todos(cs, "FASE|DEBATE");
		a1.enviar("CHAT|estoy muerto");
		ver("Chat de muertos", a2, "CHAT|MUERTOS|" + a1.nick);
		anotar("Los vivos no leen a los muertos", vidente.esperar("CHAT|MUERTOS", 1) == null, "lo ha recibido");

		todos(cs, "FASE|VOTACION");
		a1.enviar("VOTAR|" + lobo.nick);
		ver("Un muerto no vota", a1, "ERROR|NO_PERMITIDO");
		bruja.enviar("VOTAR|" + lobo.nick);
		ver("Voto publico", vidente, "VOTO|" + bruja.nick + "|" + lobo.nick);
		vidente.enviar("VOTAR|" + lobo.nick);
		lobo.enviar("PASAR");
		ver("Muere el mas votado", vidente, "MUERTO|" + lobo.nick + "|VOTO|LOBO");
		ver("Gana el pueblo", vidente, "FIN|PUEBLO|");
		ver("Se vuelve al lobby", vidente, "SALA|");
		for (Cliente c : cs) c.cola.clear();
		Thread.sleep(1000);

		System.out.println("--- PARTIDA 2: abandonos y ganan los lobos ---");
		for (Cliente c : cs) c.cola.clear();
		beto.enviar("EMPEZAR");
		repartir(cs);
		todos(cs, "FASE|NOCHE");
		lobo = porRol(cs, "LOBO", 0);
		List<Cliente> otros = new ArrayList<>(cs);
		otros.remove(lobo);
		for (Cliente c : otros.subList(0, 3)) {
			c.enviar("SALIR_SALA");
			ver(c.nick + " abandona", c, "SALIR_SALA");
			ver("Cuenta como muerto", lobo, "MUERTO|" + c.nick + "|DESCONECTADO");
		}
		String fin = ver("Ganan los lobos", lobo, "FIN|LOBOS|");
		anotar("El resumen final conserva los nicks", !fin.isEmpty() && !fin.contains("null"), fin);
		anotar("Quien se fue no recibe nada mas", otros.get(0).esperar("", 2) == null, "le siguen llegando mensajes");

		System.out.println("\nRESULTADO: " + correctas + " correctas, " + fallos + " fallos");
		System.exit(fallos == 0 ? 0 : 1);
	}
}
