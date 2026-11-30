import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.URI;
import java.net.URLDecoder;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.function.IntConsumer;

// ===================== ATUALIZAÇÃO AUTOMÁTICA (Windows e Mac) =====================
// Ao abrir, a app vê no site (coleção "versoes", a mesma do Update log) qual é a versão mais recente.
// Se for mais nova do que VERSAO_APP, mostra as novidades e, com 1 clique, descarrega o instalador
// (no GitHub Releases: o link do Windows (.exe/.msi) ou o do Mac (.pkg)), abre-o e fecha a app
// para ele a poder substituir. No Mac, o .pkg descarregado pela app não fica "em quarentena",
// por isso o macOS não o bloqueia como faz com o que vem do navegador.
public final class Atualizador {

    // >>> MUDAR A CADA VERSÃO NOVA: tem de ser igual ao número publicado na Gestão > Versões do site <<<
    public static final String VERSAO_APP = "7.0";

    public static final class Versao {
        public final String numero, notas, link;   // link do instalador para este sistema
        public final boolean obrigatoria;
        private final Map<String, Object> doc;

        Versao(String numero, String notas, String link, boolean obrigatoria, Map<String, Object> doc) {
            this.numero = numero; this.notas = notas; this.link = link; this.obrigatoria = obrigatoria; this.doc = doc;
        }

        // as notas no idioma pedido (campo "notas_EN", "notas_ES", ...); senão em inglês; senão as de "notas" (português)
        public String notas(String idioma) {
            if (!"PT".equals(idioma)) {
                String n = Nuvem.texto(doc, "notas_" + idioma).trim();
                if (n.isEmpty()) n = Nuvem.texto(doc, "notas_EN").trim();
                if (!n.isEmpty()) return n;
            }
            return notas;
        }
    }

    private Atualizador() { }

    public static boolean eWindows() {
        return System.getProperty("os.name", "").toLowerCase().contains("win");
    }

    // a atualização automática funciona no Windows e no Mac
    public static boolean suportado() {
        return eWindows() || Plataforma.MAC;
    }

    // campo da versão no site com o instalador para este sistema
    private static String campoDoLink() {
        return Plataforma.MAC ? "mac" : "windows";
    }

    // "8.10" > "8.9" (como o compararVersoes() do site)
    public static int comparar(String a, String b) {
        String[] x = a.split("[.\\-]"), y = b.split("[.\\-]");
        for (int i = 0; i < Math.max(x.length, y.length); i++) {
            int d = num(i < x.length ? x[i] : "0") - num(i < y.length ? y[i] : "0");
            if (d != 0) return d;
        }
        return 0;
    }

    private static int num(String s) {
        try { return Integer.parseInt(s.replaceAll("\\D.*$", "")); } catch (NumberFormatException e) { return 0; }
    }

    // a versão mais recente que tenha instalador para Windows, se for mais nova do que esta; senão null
    public static Versao procurar() throws IOException, InterruptedException {
        List<Map<String, Object>> docs = Nuvem.lerColecao("versoes");
        Versao melhor = null;
        for (Map<String, Object> d : docs) {
            String n = Nuvem.texto(d, "versao").trim(), link = Nuvem.texto(d, campoDoLink()).trim();
            if (n.isEmpty() || !link.startsWith("https://")) continue;
            if (melhor == null || comparar(n, melhor.numero) > 0)
                melhor = new Versao(n, Nuvem.texto(d, "notas"), link, Boolean.TRUE.equals(d.get("obrigatoria")), d);
        }
        return melhor != null && comparar(melhor.numero, VERSAO_APP) > 0 ? melhor : null;
    }

    // descarrega o instalador para a pasta temporária; progresso de 0 a 100 (-1 se o tamanho não for conhecido)
    public static File descarregar(Versao v, IntConsumer progresso) throws IOException, InterruptedException {
        HttpRequest pedido = HttpRequest.newBuilder(URI.create(v.link))
                .timeout(Duration.ofMinutes(10))
                .header("User-Agent", "Unifild/" + VERSAO_APP)
                .GET().build();
        HttpResponse<InputStream> r = Nuvem.CLIENTE.send(pedido, HttpResponse.BodyHandlers.ofInputStream());
        if (r.statusCode() != 200) throw new IOException("HTTP " + r.statusCode());

        String nome = nomeDoFicheiro(r.uri().getPath(), v.link, v.numero);
        File pasta = new File(System.getProperty("java.io.tmpdir"), "Unifild-atualizacao");
        if (!pasta.isDirectory() && !pasta.mkdirs()) throw new IOException("Sem acesso a " + pasta);
        File destino = new File(pasta, nome);
        File parcial = new File(pasta, nome + ".part");

        long total = r.headers().firstValueAsLong("Content-Length").orElse(-1);
        try (InputStream in = r.body(); OutputStream out = Files.newOutputStream(parcial.toPath())) {
            byte[] buf = new byte[64 * 1024];
            long lidos = 0;
            int ultimo = -2, n;
            while ((n = in.read(buf)) > 0) {
                if (Thread.currentThread().isInterrupted()) throw new InterruptedException();
                out.write(buf, 0, n);
                lidos += n;
                int p = total > 0 ? (int) (lidos * 100 / total) : -1;
                if (p != ultimo) { ultimo = p; progresso.accept(p); }
            }
        }
        Files.move(parcial.toPath(), destino.toPath(), StandardCopyOption.REPLACE_EXISTING);
        progresso.accept(100);
        return destino;
    }

    // "Unifild-8.0.msi" a partir do link (depois dos redireccionamentos); se não der, um nome por defeito
    private static String nomeDoFicheiro(String caminhoFinal, String link, String versao) {
        for (String c : new String[]{caminhoFinal, URI.create(link).getPath()}) {
            if (c == null) continue;
            String n = URLDecoder.decode(c.substring(c.lastIndexOf('/') + 1), StandardCharsets.UTF_8)
                    .replaceAll("[\\\\/:*?\"<>|]", "_");
            String m = n.toLowerCase();
            if (m.endsWith(".msi") || m.endsWith(".exe") || m.endsWith(".pkg") || m.endsWith(".dmg")) return n;
        }
        return "Unifild-" + versao.replaceAll("[^\\w.\\-]", "_") + (Plataforma.MAC ? ".pkg" : "-setup.exe");
    }

    // abre o instalador (o .msi pelo msiexec) — depois disto a app deve fechar
    public static void instalar(File instalador) throws IOException {
        String caminho = instalador.getAbsolutePath();
        ProcessBuilder pb = Plataforma.MAC
                ? new ProcessBuilder("open", caminho)            // Mac: abre o Instalador do macOS (.pkg) ou o .dmg
                : caminho.toLowerCase().endsWith(".msi")
                ? new ProcessBuilder("msiexec", "/i", caminho)
                : new ProcessBuilder(caminho);
        pb.directory(instalador.getParentFile());
        pb.start();
    }
}
