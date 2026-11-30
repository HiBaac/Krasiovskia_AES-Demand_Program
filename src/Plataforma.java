import java.awt.*;
import java.io.File;
import java.util.*;

/**
 * Tudo o que muda entre Windows e macOS fica aqui: pastas, fontes, ícone e arranque.
 * No Windows o comportamento é o mesmo de sempre (tudo ao lado do programa).
 */
public final class Plataforma {
    // (igual na app de Windows e na de Mac: no Windows estes métodos não mudam nada)

    public static final boolean MAC = System.getProperty("os.name", "").toLowerCase().contains("mac");
    private static final String NOME_APP = "Unifild";

    private static File pastaPrograma;
    private static File pastaDados;

    private Plataforma() { }

    // ===================== ARRANQUE =====================
    // tem de ser chamado no início do main, antes de abrir qualquer janela
    public static void prepararArranque() {
        if (!MAC) return;
        System.setProperty("apple.awt.application.name", NOME_APP);    // nome no menu do topo e no Dock
        System.setProperty("apple.awt.application.appearance", "system"); // barra de título clara/escura como o macOS
        System.setProperty("apple.laf.useScreenMenuBar", "true");       // menus na barra do topo do ecrã
    }

    // no Mac o ⌘Q fecha a app sem avisar as janelas: assim passa pelo windowClosing e a janela fica guardada
    public static void prepararSaida() {
        if (!MAC) return;
        try {
            if (Desktop.isDesktopSupported()
                    && Desktop.getDesktop().isSupported(Desktop.Action.APP_QUIT_STRATEGY)) {
                Desktop.getDesktop().setQuitStrategy(java.awt.desktop.QuitStrategy.CLOSE_ALL_WINDOWS);
            }
        } catch (Exception ignorado) {
            // nada a fazer
        }
    }

    // no Mac o ícone da janela não aparece em lado nenhum: o que conta é o do Dock
    public static void definirIcone(Window janela, Image icone) {
        if (icone == null) return;
        janela.setIconImage(icone);
        if (!MAC) return;
        try {
            if (Taskbar.isTaskbarSupported() && Taskbar.getTaskbar().isSupported(Taskbar.Feature.ICON_IMAGE)) {
                Taskbar.getTaskbar().setIconImage(icone);
            }
        } catch (Exception ignorado) {
            // nada a fazer
        }
    }

    // vários tamanhos do ícone (barra de tarefas, Alt+Tab...); no Mac o maior vai para o Dock
    public static void definirIcones(Window janela, java.util.List<Image> icones) {
        if (icones == null || icones.isEmpty()) return;
        janela.setIconImages(icones);
        if (!MAC) return;
        Image maior = icones.get(0);
        for (Image i : icones) if (i.getWidth(null) > maior.getWidth(null)) maior = i;
        definirIcone(janela, maior);
    }

    // ===================== PASTAS =====================
    /**
     * Pasta com os ficheiros que vêm com o programa (Game-Manual, database/Demads_base.db, fontes, icon.png).
     * No Windows e no VS Code é a pasta de trabalho; dentro de uma .app do Mac é a pasta onde está o jar.
     */
    public static synchronized File pastaPrograma() {
        if (pastaPrograma != null) return pastaPrograma;
        java.util.List<File> candidatas = new ArrayList<>();
        candidatas.add(new File(System.getProperty("user.dir")).getAbsoluteFile());
        try {
            File jar = new File(Plataforma.class.getProtectionDomain().getCodeSource().getLocation().toURI());
            candidatas.add(jar.isFile() ? jar.getParentFile() : jar);
        } catch (Exception ignorado) {
            // fica só com a pasta de trabalho
        }
        for (File p : candidatas) {
            if (p != null && (new File(p, "Game-Manual").isDirectory() || new File(p, "database").isDirectory())) {
                return pastaPrograma = p;
            }
        }
        return pastaPrograma = candidatas.get(0);
    }

    /** Um ficheiro ou pasta que vem com o programa (só para ler). */
    public static File recurso(String caminho) {
        return new File(pastaPrograma(), caminho);
    }

    /**
     * Pasta "database" onde a app escreve o Demads.db.
     * Windows: ao lado do programa, como sempre.
     * macOS: ~/Library/Application Support/Unifild/database (dentro da .app não se pode escrever).
     */
    public static synchronized File pastaDados() {
        if (pastaDados != null) return pastaDados;
        if (MAC) {
            pastaDados = new File(System.getProperty("user.home"),
                    "Library/Application Support/" + NOME_APP + "/database");
            pastaDados.mkdirs();
        } else {
            pastaDados = recurso("database");
        }
        return pastaDados;
    }

    /** true quando a base de dados não fica ao lado do programa (macOS): a primeira cópia é normal. */
    public static boolean dadosSeparados() {
        return !pastaDados().getAbsoluteFile().equals(recurso("database").getAbsoluteFile());
    }

    // ===================== FONTES =====================
    private static Set<String> instaladas;

    private static synchronized boolean existe(String familia) {
        if (instaladas == null) {
            instaladas = new HashSet<>(Arrays.asList(
                    GraphicsEnvironment.getLocalGraphicsEnvironment().getAvailableFontFamilyNames()));
        }
        return instaladas.contains(familia);
    }

    private static final String[] SEM_SERIFA = {"Helvetica Neue", "Helvetica", "Arial", Font.SANS_SERIF};
    private static final String[] ESTREITAS  = {"Avenir Next Condensed", "Helvetica Neue", Font.SANS_SERIF};
    private static final String[] MONO       = {"Menlo", "Monaco", "Courier New", Font.MONOSPACED};

    /**
     * Devolve a fonte pedida se existir neste computador; senão a parecida que houver.
     * No Windows as fontes existem, por isso fica tudo igual.
     */
    public static String fonte(String nome) {
        if (nome == null || existe(nome)) return nome;
        String[] alternativas;
        switch (nome) {
            case "Consolas": case "Cascadia Code": case "OCR A Extended": alternativas = MONO; break;
            case "Agency FB": alternativas = ESTREITAS; break;
            default: alternativas = SEM_SERIFA;          // Segoe UI, Calibri, Tahoma, ...
        }
        for (String a : alternativas) {
            if (a.equals(Font.SANS_SERIF) || a.equals(Font.MONOSPACED) || existe(a)) return a;
        }
        return Font.SANS_SERIF;
    }
}
