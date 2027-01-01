package com.axel.autoestereo;
import com.sun.net.httpserver.*; import java.net.*; import java.util.*; import java.util.concurrent.*;
/** La conexion con la cuenta, contra un Spotify de mentira. */
public class PruebaNube {
  static int mal = 0; static void ve(String n, boolean b, Object d) { System.out.println((b ? "bien " : "MAL  ") + n + (b ? "" : "  -> " + d)); if (!b) mal++; }
  static final List<String> pidio = new CopyOnWriteArrayList<>(); static volatile String aparatos = "", estado = "";
  static void espera(Callable<Boolean> x) throws Exception { long f = System.currentTimeMillis() + 6000; while (!x.call() && System.currentTimeMillis() < f) Thread.sleep(30); }
  public static void main(String[] z) throws Exception {
    HttpServer s = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0); s.setExecutor(Executors.newCachedThreadPool(r -> { Thread t = new Thread(r); t.setDaemon(true); return t; }));
    s.createContext("/", h -> { String u = h.getRequestURI().toString(), c = new String(h.getRequestBody().readAllBytes(), "UTF-8"); pidio.add(h.getRequestMethod() + " " + u + " " + c); String r = u.startsWith("/api/token") ? "{\"access_token\":\"a\",\"refresh_token\":\"r\",\"expires_in\":3600}" : u.startsWith("/v1/me/player/devices") ? aparatos : u.startsWith("/v1/search") ? "{\"tracks\":{\"items\":[{\"uri\":\"spotify:track:1\",\"name\":\"Nunca es suficiente\",\"artists\":[{\"name\":\"Los Angeles Azules\"}]}]},\"playlists\":{\"items\":[{\"uri\":\"spotify:playlist:9\",\"name\":\"Cumbias\"}]}}" : u.equals("/v1/me/player") ? estado : ""; byte[] b = r.getBytes("UTF-8"); h.sendResponseHeaders(b.length == 0 ? 204 : 200, b.length == 0 ? -1 : b.length); h.getResponseBody().write(b); h.close(); });
    s.start(); String base = "http://127.0.0.1:" + s.getAddress().getPort();
    Map<String, String> g = new ConcurrentHashMap<>(); String[] dijo = {""};
    Nube n = new Nube(new SpotifyWeb.Almacen() { public String leer(String k) { return g.getOrDefault(k, ""); } public void guardar(String k, String v) { g.put(k, v); } }, new Nube.Casa() { public String[] nombres() { return new String[]{"B9212B"}; } public boolean ruido() { return false; } public void entro(boolean b, String d) { dijo[0] = b + d; } });
    n.web.cuentas = base; n.web.api = base + "/v1"; n.web.pausa = 1;
    ve("sin cuenta no hace nada", !n.buscar("x") && !n.mandar("play"), "");
    String u = n.entrar(); ve("pide entrar con la direccion ya registrada", u.contains("redirect_uri=http%3A%2F%2F127.0.0.1%3A8888%2Fcallback") && u.contains("code_challenge_method=S256"), u);
    String e = u.replaceAll(".*&state=([^&]+).*", "$1");
    new URL("http://127.0.0.1:8888/callback?code=x&state=falso").openStream().readAllBytes(); ve("una respuesta falsa no entra", !n.conectada(), "");
    new URL("http://127.0.0.1:8888/callback?code=bueno&state=" + e).openStream().readAllBytes(); espera(() -> dijo[0].startsWith("true")); ve("queda conectada", n.conectada() && dijo[0].startsWith("true"), dijo[0]);
    aparatos = "{\"devices\":[{\"id\":\"tel\",\"name\":\"Armor 30\",\"type\":\"Smartphone\",\"is_active\":true}]}"; pidio.clear(); n.buscar("nunca es suficiente"); Thread.sleep(700); ve("solo esta el telefono: NO toca ahi", pidio.toString().indexOf("/play?") < 0 && !n.sabeCual(), pidio);
    aparatos = aparatos.replace("]}", ",{\"id\":\"est\",\"name\":\"B9212B\",\"type\":\"Tablet\",\"is_active\":false}]}"); n.olvida(); n.buscar("nunca es suficiente"); espera(() -> pidio.toString().contains("/play?")); ve("toca en el estereo", pidio.toString().contains("PUT /v1/me/player/play?device_id=est") && !pidio.toString().contains("device_id=tel") && pidio.toString().contains("spotify:track:1"), pidio);
    Thread.sleep(300); int k = pidio.size(); n.buscar("nunca es suficiente"); Thread.sleep(400); ve("repetida no se pide doble", pidio.size() == k, pidio.size() - k);
    n.buscar("cumbias"); espera(() -> pidio.toString().contains("spotify:playlist:9")); ve("un genero pone una lista", pidio.toString().contains("spotify:playlist:9"), "");
    estado = "{\"device\":{\"id\":\"est\"},\"is_playing\":true,\"progress_ms\":5000,\"item\":{\"name\":\"A\",\"duration_ms\":200000,\"artists\":[{\"name\":\"B\"}]}}"; Thread.sleep(3200); n.mirar(true); espera(() -> n.dura == 200000); ve("sabe que suena y cuanto dura", n.titulo.equals("A, B") && n.va() >= 5000, n.titulo);
    n.mandar("next"); espera(() -> pidio.toString().contains("/next")); ve("siguiente, aqui", pidio.toString().contains("POST /v1/me/player/next?device_id=est"), "");
    LinkedHashMap<String, String> m = new LinkedHashMap<>(); m.put("1", "B9212B"); m.put("2", "B9212B"); ve("dos iguales: pregunta", Nube.cual(m, new String[]{"B9212B"}).isEmpty(), "");
    System.out.println(mal == 0 ? "NUBE: TODO BIEN" : "NUBE: HAY " + mal + " FALLAS"); System.exit(mal);
  } }
