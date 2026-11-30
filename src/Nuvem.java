import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

// ===================== LIGAÇÃO AO SITE (unifild.web.app) =====================
// A app lê, só para consulta, as coleções públicas da base de dados do site (Firestore do projeto "unifild")
// pela API REST do Google: não precisa de conta nem de chave, porque as regras do site deixam toda a gente
// ler "versoes" (atualizações) e "glossario"/"categorias" (glossário). A app nunca escreve nada.
public final class Nuvem {

    // (-Dunifild.firestore=... só serve para testar com um servidor local)
    private static final String BASE = System.getProperty("unifild.firestore",
            "https://firestore.googleapis.com/v1/projects/unifild/databases/(default)/documents/");

    // segue os redireccionamentos (os links do GitHub Releases passam por um)
    static final HttpClient CLIENTE = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(8))
            .followRedirects(HttpClient.Redirect.NORMAL)
            .build();

    private Nuvem() { }

    // todos os documentos de uma coleção: cada um é um mapa campo -> valor (String, Long, Double, Boolean,
    // List, Map ou null), mais "_id" com o identificador do documento
    public static List<Map<String, Object>> lerColecao(String colecao) throws IOException, InterruptedException {
        List<Map<String, Object>> lista = new ArrayList<>();
        String pagina = null;
        do {
            String url = BASE + colecao + "?pageSize=300"
                    + (pagina != null ? "&pageToken=" + URLEncoder.encode(pagina, StandardCharsets.UTF_8) : "");
            HttpRequest pedido = HttpRequest.newBuilder(URI.create(url))
                    .timeout(Duration.ofSeconds(15))
                    .header("Accept", "application/json")
                    .GET().build();
            HttpResponse<String> r = CLIENTE.send(pedido, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            if (r.statusCode() != 200) throw new IOException("HTTP " + r.statusCode() + " ao ler " + colecao);

            Object raiz = Json.ler(r.body());
            if (!(raiz instanceof Map<?, ?> m)) break;
            Object docs = m.get("documents");
            if (docs instanceof List<?> l) {
                for (Object d : l) {
                    if (!(d instanceof Map<?, ?> doc)) continue;
                    Map<String, Object> campos = new LinkedHashMap<>();
                    String nome = String.valueOf(doc.get("name"));
                    campos.put("_id", nome.substring(nome.lastIndexOf('/') + 1));
                    if (doc.get("fields") instanceof Map<?, ?> f) {
                        for (Map.Entry<?, ?> e : f.entrySet()) campos.put(String.valueOf(e.getKey()), valor(e.getValue()));
                    }
                    lista.add(campos);
                }
            }
            pagina = m.get("nextPageToken") instanceof String s && !s.isEmpty() ? s : null;
        } while (pagina != null);
        return lista;
    }

    // o Firestore manda cada valor com o tipo: {"stringValue": "..."}, {"integerValue": "3"}, ...
    private static Object valor(Object v) {
        if (!(v instanceof Map<?, ?> m) || m.isEmpty()) return null;
        Map.Entry<?, ?> e = m.entrySet().iterator().next();
        Object x = e.getValue();
        switch (String.valueOf(e.getKey())) {
            case "stringValue", "timestampValue", "referenceValue": return x == null ? null : String.valueOf(x);
            case "booleanValue": return Boolean.TRUE.equals(x);
            case "integerValue":
                try { return Long.parseLong(String.valueOf(x)); } catch (NumberFormatException ex) { return null; }
            case "doubleValue": return x instanceof Number n ? n.doubleValue() : null;
            case "arrayValue": {
                List<Object> l = new ArrayList<>();
                if (x instanceof Map<?, ?> a && a.get("values") instanceof List<?> vs) for (Object y : vs) l.add(valor(y));
                return l;
            }
            case "mapValue": {
                Map<String, Object> mm = new LinkedHashMap<>();
                if (x instanceof Map<?, ?> a && a.get("fields") instanceof Map<?, ?> f)
                    for (Map.Entry<?, ?> y : f.entrySet()) mm.put(String.valueOf(y.getKey()), valor(y.getValue()));
                return mm;
            }
            default: return null;                    // nullValue e tipos que a app não usa
        }
    }

    static String texto(Map<String, Object> doc, String campo) {
        Object v = doc.get(campo);
        return v == null ? "" : String.valueOf(v);
    }

    // ---------- leitor de JSON pequeno (só o que a resposta do Firestore usa) ----------
    static final class Json {
        private final String s;
        private int i;

        private Json(String s) { this.s = s; }

        static Object ler(String texto) throws IOException {
            Json j = new Json(texto);
            j.espacos();
            Object v = j.valor();
            return v;
        }

        private void espacos() { while (i < s.length() && Character.isWhitespace(s.charAt(i))) i++; }

        private IOException erro() { return new IOException("JSON inválido na posição " + i); }

        private Object valor() throws IOException {
            espacos();
            if (i >= s.length()) throw erro();
            char c = s.charAt(i);
            if (c == '{') return objeto();
            if (c == '[') return lista();
            if (c == '"') return cadeia();
            if (s.startsWith("true", i)) { i += 4; return Boolean.TRUE; }
            if (s.startsWith("false", i)) { i += 5; return Boolean.FALSE; }
            if (s.startsWith("null", i)) { i += 4; return null; }
            return numero();
        }

        private Map<String, Object> objeto() throws IOException {
            Map<String, Object> m = new LinkedHashMap<>();
            i++;                                     // {
            espacos();
            if (i < s.length() && s.charAt(i) == '}') { i++; return m; }
            while (true) {
                espacos();
                if (i >= s.length() || s.charAt(i) != '"') throw erro();
                String chave = cadeia();
                espacos();
                if (i >= s.length() || s.charAt(i) != ':') throw erro();
                i++;
                m.put(chave, valor());
                espacos();
                if (i >= s.length()) throw erro();
                char c = s.charAt(i++);
                if (c == '}') return m;
                if (c != ',') throw erro();
            }
        }

        private List<Object> lista() throws IOException {
            List<Object> l = new ArrayList<>();
            i++;                                     // [
            espacos();
            if (i < s.length() && s.charAt(i) == ']') { i++; return l; }
            while (true) {
                l.add(valor());
                espacos();
                if (i >= s.length()) throw erro();
                char c = s.charAt(i++);
                if (c == ']') return l;
                if (c != ',') throw erro();
            }
        }

        private String cadeia() throws IOException {
            StringBuilder b = new StringBuilder();
            i++;                                     // "
            while (i < s.length()) {
                char c = s.charAt(i++);
                if (c == '"') return b.toString();
                if (c != '\\') { b.append(c); continue; }
                if (i >= s.length()) break;
                char e = s.charAt(i++);
                switch (e) {
                    case 'n' -> b.append('\n');
                    case 't' -> b.append('\t');
                    case 'r' -> b.append('\r');
                    case 'b' -> b.append('\b');
                    case 'f' -> b.append('\f');
                    case 'u' -> {
                        if (i + 4 > s.length()) throw erro();
                        b.append((char) Integer.parseInt(s.substring(i, i + 4), 16));
                        i += 4;
                    }
                    default -> b.append(e);          // \" \\ \/
                }
            }
            throw erro();
        }

        private Object numero() throws IOException {
            int ini = i;
            while (i < s.length() && "+-0123456789.eE".indexOf(s.charAt(i)) >= 0) i++;
            if (ini == i) throw erro();
            String n = s.substring(ini, i);
            try {
                if (n.contains(".") || n.contains("e") || n.contains("E")) return Double.parseDouble(n);
                return Long.parseLong(n);
            } catch (NumberFormatException ex) { throw erro(); }
        }
    }
}
