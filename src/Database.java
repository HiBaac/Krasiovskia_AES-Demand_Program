import java.io.File;
import java.sql.*;

public class Database {

    // Windows: ao lado do programa; macOS: na pasta Application Support do utilizador (ver Plataforma)
    private static final File BD = new File(Plataforma.pastaDados(), "Demads.db");
    private static final File BD_BASE = Plataforma.recurso("database/Demads_base.db");   // cópia limpa, posta pelo instalador

    private static Connection getConnection() throws SQLException {
        File bd = BD.getAbsoluteFile();
        // o SQLite cria um ficheiro vazio se ele não existir: isso nunca pode acontecer à base de dados da app
        if (!bd.isFile()) throw new SQLException("Base de dados em falta: " + bd);
        return DriverManager.getConnection("jdbc:sqlite:" + bd.getPath());
    }

    public enum EstadoBD { OK, REPOSTA, EM_FALTA }

    // Ao arrancar: se o Demads.db faltar ou estiver estragado (sem a tabela de valores),
    // repõe-no a partir do Demads_base.db que o instalador deixou na pasta database.
    public static EstadoBD verificarBaseDeDados() {
        File bd = BD.getAbsoluteFile();
        if (bd.isFile() && bdValida(bd)) {
            sincronizarTextos(bd);
            return EstadoBD.OK;
        }
        File base = BD_BASE.getAbsoluteFile();
        if (!base.isFile()) return EstadoBD.EM_FALTA;
        // no Mac a base de dados vive fora da app: na primeira vez é normal ainda não existir
        boolean primeiraVez = !bd.exists() && Plataforma.dadosSeparados();
        try {
            if (bd.isFile()) {      // estragada: fica guardada à parte, não se apaga
                java.nio.file.Files.move(bd.toPath(), new File(bd.getParentFile(), "Demads_estragada.db").toPath(),
                        java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            }
            java.nio.file.Files.copy(base.toPath(), bd.toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            bd.setWritable(true, true);   // a cópia herda o "só leitura" do original (ex.: dentro da .app do Mac)
            return primeiraVez ? EstadoBD.OK : EstadoBD.REPOSTA;
        } catch (java.io.IOException e) {
            System.out.println("ERRO verificarBaseDeDados(): " + e.getMessage());
            return EstadoBD.EM_FALTA;
        }
    }

    // As traduções vêm na cópia limpa (Demads_base.db), que o instalador substitui em cada versão.
    // Como a base de dados do utilizador é mantida nas atualizações, os textos novos ou corrigidos
    // passam daqui para ela; o histórico, os cálculos e o idioma escolhido não são tocados.
    private static void sincronizarTextos(File bd) {
        File base = BD_BASE.getAbsoluteFile();
        if (!base.isFile() || base.equals(bd)) return;
        try (Connection conn = DriverManager.getConnection("jdbc:sqlite:" + bd.getPath());
             Statement st = conn.createStatement()) {
            st.execute("ATTACH DATABASE '" + base.getPath().replace("'", "''") + "' AS base");
            try {
                conn.setAutoCommit(false);
                st.executeUpdate("INSERT OR IGNORE INTO Idioma (Codigo, Nome, saudacao, continuar, escolhido) "
                        + "SELECT Codigo, Nome, saudacao, continuar, 0 FROM base.Idioma");
                st.executeUpdate("INSERT OR IGNORE INTO Texto (chave, descricao) SELECT chave, descricao FROM base.Texto");
                int n = st.executeUpdate("INSERT OR REPLACE INTO Traducao (Codigo, chave, texto) "
                        + "SELECT b.Codigo, b.chave, b.texto FROM base.Traducao b "
                        + "LEFT JOIN Traducao t ON t.Codigo = b.Codigo AND t.chave = b.chave "
                        + "WHERE t.texto IS NULL OR t.texto <> b.texto");
                conn.commit();
                if (n > 0) System.out.println("Traduções atualizadas a partir da cópia limpa: " + n);
            } catch (SQLException e) {
                conn.rollback();
                throw e;
            } finally {
                conn.setAutoCommit(true);
                st.execute("DETACH DATABASE base");
            }
        } catch (SQLException e) {
            System.out.println("Traduções não sincronizadas: " + e.getMessage());   // a app funciona na mesma
        }
    }

    private static boolean bdValida(File bd) {
        try (Connection conn = DriverManager.getConnection("jdbc:sqlite:" + bd.getPath());
             Statement st = conn.createStatement();
             ResultSet rs = st.executeQuery("SELECT COUNT(*) FROM sqlite_master WHERE type = 'table' "
                     + "AND name IN ('tabela_valores', 'Traducao')")) {
            return rs.next() && rs.getInt(1) == 2;
        } catch (SQLException e) {
            return false;
        }
    }

    public static Integer getValorPorId(int id) {
        Integer valor = null;
        String sql = "SELECT valor FROM tabela_valores WHERE id = ?";

        try (Connection conn = getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setInt(1, id);
            ResultSet rs = stmt.executeQuery();

            if (rs.next()) {
                valor = rs.getInt("valor");
            }

        } catch (SQLException e) {
            System.out.println("ERRO getValorPorId(): " + e.getMessage());
        }

        return valor;
    }

    public static void inserirHistorico(int valorInserido, int valorConvertido, float ajuste) {

        String sql = "INSERT INTO historico (Valor_inserido, Valor_convertido, Ajustes, Data) "
                   + "VALUES (?, ?, ?, CURRENT_TIMESTAMP)";

        try (Connection conn = getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setInt(1, valorInserido);
            stmt.setInt(2, valorConvertido);
            stmt.setFloat(3, ajuste);

            stmt.executeUpdate();

        } catch (SQLException e) {
            System.out.println("ERRO inserirHistorico(): " + e.getMessage());
        }
    }

    // histórico: {id, data, demanda, ajustes, reator}, do cálculo mais recente para o mais antigo
    public static java.util.List<Object[]> getHistorico() {
        java.util.List<Object[]> lista = new java.util.ArrayList<>();
        String sql = "SELECT id, Data, Valor_inserido, Ajustes, Valor_convertido FROM historico ORDER BY id DESC";

        try (Connection conn = getConnection();
             Statement st = conn.createStatement();
             ResultSet rs = st.executeQuery(sql)) {

            while (rs.next()) {
                lista.add(new Object[] { rs.getInt(1), rs.getString(2), rs.getInt(3), rs.getDouble(4), rs.getInt(5) });
            }

        } catch (SQLException e) {
            System.out.println("ERRO getHistorico(): " + e.getMessage());
        }
        return lista;
    }

    // apaga uma linha do histórico
    public static void apagarHistorico(int id) {
        try (Connection conn = getConnection()) {
            try (PreparedStatement ps = conn.prepareStatement("DELETE FROM historico_has_valores WHERE historico_id = ?")) {
                ps.setInt(1, id);
                ps.executeUpdate();
            }
            try (PreparedStatement ps = conn.prepareStatement("DELETE FROM historico WHERE id = ?")) {
                ps.setInt(1, id);
                ps.executeUpdate();
            }
        } catch (SQLException e) {
            System.out.println("ERRO apagarHistorico(): " + e.getMessage());
        }
    }

    // apaga o histórico todo e volta a pôr a contagem dos id a zero
    public static void limparHistorico() {
        try (Connection conn = getConnection();
             Statement st = conn.createStatement()) {

            st.executeUpdate("DELETE FROM historico_has_valores");
            st.executeUpdate("DELETE FROM historico");
            st.executeUpdate("DELETE FROM sqlite_sequence WHERE name = 'historico'");

        } catch (SQLException e) {
            System.out.println("ERRO limparHistorico(): " + e.getMessage());
        }
    }

    // ===================== TABELA CALCULOS (calculadora) =====================
    // o que se faz na calculadora fica guardado para se poder ir buscar mais tarde.
    // aplicacao: "calc" (Cálculo), "func" (Funções), "eq" (Equações) ou "xe" (Xénon)
    // expressao / exato / aproximado: o que aparece no histórico; dados: o que volta para os campos
    private static void prepararTabelaCalculos(Connection conn) throws SQLException {
        try (Statement st = conn.createStatement()) {
            st.executeUpdate("CREATE TABLE IF NOT EXISTS calculos ("
                    + "id INTEGER PRIMARY KEY AUTOINCREMENT, "
                    + "aplicacao TEXT NOT NULL DEFAULT 'calc', "
                    + "expressao TEXT NOT NULL, "
                    + "exato TEXT, "
                    + "aproximado TEXT, "
                    + "dados TEXT, "
                    + "data TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP)");
            // BD de uma versão anterior (só com o Cálculo): acrescenta as colunas que faltam
            java.util.Set<String> colunas = new java.util.HashSet<>();
            try (ResultSet rs = st.executeQuery("PRAGMA table_info(calculos)")) {
                while (rs.next()) colunas.add(rs.getString("name").toLowerCase());
            }
            if (!colunas.contains("aplicacao")) st.executeUpdate("ALTER TABLE calculos ADD COLUMN aplicacao TEXT NOT NULL DEFAULT 'calc'");
            if (!colunas.contains("dados")) st.executeUpdate("ALTER TABLE calculos ADD COLUMN dados TEXT");
        }
    }

    public static void guardarCalculo(String aplicacao, String expressao, String exato, String aproximado, String dados) {
        String sql = "INSERT INTO calculos (aplicacao, expressao, exato, aproximado, dados, data) "
                + "VALUES (?, ?, ?, ?, ?, datetime('now', 'localtime'))";
        try (Connection conn = getConnection()) {
            prepararTabelaCalculos(conn);
            // Funções / Equações / Xénon: se já houver um registo igual, passa para o topo (não fica repetido)
            if (dados != null) {
                try (PreparedStatement ps = conn.prepareStatement("DELETE FROM calculos WHERE aplicacao = ? AND dados = ?")) {
                    ps.setString(1, aplicacao);
                    ps.setString(2, dados);
                    ps.executeUpdate();
                }
            }
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, aplicacao);
                ps.setString(2, expressao);
                ps.setString(3, exato);
                ps.setString(4, aproximado);
                ps.setString(5, dados);
                ps.executeUpdate();
            }
        } catch (SQLException e) {
            System.out.println("ERRO guardarCalculo(): " + e.getMessage());
        }
    }

    // os dados do último registo de uma aplicação (para não guardar duas vezes seguidas a mesma coisa)
    public static String ultimosDados(String aplicacao) {
        try (Connection conn = getConnection()) {
            prepararTabelaCalculos(conn);
            try (PreparedStatement ps = conn.prepareStatement(
                    "SELECT COALESCE(dados, expressao) FROM calculos WHERE aplicacao = ? ORDER BY id DESC LIMIT 1")) {
                ps.setString(1, aplicacao);
                try (ResultSet rs = ps.executeQuery()) { return rs.next() ? rs.getString(1) : null; }
            }
        } catch (SQLException e) {
            System.out.println("ERRO ultimosDados(): " + e.getMessage());
            return null;
        }
    }

    // registos {id, expressão, exato, aproximado, data, dados} de uma aplicação, do mais recente para o mais antigo;
    // filtro (opcional) procura na expressão e no resultado
    public static java.util.List<String[]> getCalculos(String aplicacao, String filtro) {
        java.util.List<String[]> lista = new java.util.ArrayList<>();
        String sql = "SELECT id, expressao, exato, aproximado, data, dados FROM calculos WHERE aplicacao = ? "
                + "AND (? = '' OR expressao LIKE ? OR exato LIKE ? OR aproximado LIKE ?) "
                + "ORDER BY id DESC LIMIT 500";
        String f = filtro == null ? "" : filtro.trim();
        try (Connection conn = getConnection()) {
            prepararTabelaCalculos(conn);
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, aplicacao);
                ps.setString(2, f);
                for (int i = 3; i <= 5; i++) ps.setString(i, "%" + f + "%");
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) lista.add(new String[]{rs.getString(1), rs.getString(2), rs.getString(3),
                            rs.getString(4), rs.getString(5), rs.getString(6)});
                }
            }
        } catch (SQLException e) {
            System.out.println("ERRO getCalculos(): " + e.getMessage());
        }
        return lista;
    }

    public static void apagarCalculo(int id) {
        try (Connection conn = getConnection();
             PreparedStatement ps = conn.prepareStatement("DELETE FROM calculos WHERE id = ?")) {
            ps.setInt(1, id);
            ps.executeUpdate();
        } catch (SQLException e) {
            System.out.println("ERRO apagarCalculo(): " + e.getMessage());
        }
    }

    // quanto o histórico ocupa: {nº de registos, bytes} — de uma aplicação, ou de todas (aplicacao = null).
    // bytes = o texto guardado (UTF-8) + cerca de 40 bytes por registo (id, data e cabeçalho da linha)
    public static long[] tamanhoCalculos(String aplicacao) {
        String sql = "SELECT COUNT(*), COALESCE(SUM(LENGTH(CAST(aplicacao AS BLOB)) + LENGTH(CAST(expressao AS BLOB)) "
                + "+ COALESCE(LENGTH(CAST(exato AS BLOB)), 0) + COALESCE(LENGTH(CAST(aproximado AS BLOB)), 0) "
                + "+ COALESCE(LENGTH(CAST(dados AS BLOB)), 0) + LENGTH(data) + 21), 0) FROM calculos"
                + (aplicacao == null ? "" : " WHERE aplicacao = ?");
        try (Connection conn = getConnection()) {
            prepararTabelaCalculos(conn);
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                if (aplicacao != null) ps.setString(1, aplicacao);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) return new long[]{rs.getLong(1), rs.getLong(2)};
                }
            }
        } catch (SQLException e) {
            System.out.println("ERRO tamanhoCalculos(): " + e.getMessage());
        }
        return new long[]{0, 0};
    }

    // tamanho do ficheiro da base de dados (Demads.db) em bytes
    public static long tamanhoBD() {
        java.io.File f = BD.getAbsoluteFile();
        return f.exists() ? f.length() : 0;
    }

    // apaga os históricos de todas as aplicações (Cálculo, Funções, Equações e Xénon)
    public static void limparTodosCalculos() {
        try (Connection conn = getConnection()) {
            prepararTabelaCalculos(conn);
            try (Statement st = conn.createStatement()) {
                st.executeUpdate("DELETE FROM calculos");
                st.executeUpdate("VACUUM");
            }
        } catch (SQLException e) {
            System.out.println("ERRO limparTodosCalculos(): " + e.getMessage());
        }
    }

    // apaga o histórico de uma aplicação
    public static void limparCalculos(String aplicacao) {
        try (Connection conn = getConnection()) {
            prepararTabelaCalculos(conn);
            try (PreparedStatement ps = conn.prepareStatement("DELETE FROM calculos WHERE aplicacao = ?")) {
                ps.setString(1, aplicacao);
                ps.executeUpdate();
            }
            // o SQLite não encolhe o ficheiro sozinho: VACUUM devolve o espaço apagado
            try (Statement st = conn.createStatement()) { st.executeUpdate("VACUUM"); }
        } catch (SQLException e) {
            System.out.println("ERRO limparCalculos(): " + e.getMessage());
        }
    }

    // ===================== TABELA IDIOMA =====================
    // idiomas disponíveis, saudação do primeiro arranque e idioma escolhido (escolhido = 1)
    private static final String[][] IDIOMAS = {
        {"PT", "Português",   "Olá",       "Continuar"},
        {"EN", "English",     "Hello",     "Continue"},
        {"ES", "Español",     "¡Hola!",    "Continuar"},
        {"PL", "Polski",      "Cześć",     "Dalej"},
        {"CS", "Čeština",     "Dobrý den", "Pokračovat"},
        {"DE", "Deutsch",     "Hallo",     "Weiter"},
        {"RU", "Русский",     "Привет",    "Продолжить"},
        {"LV", "Latviešu",    "Sveiki",    "Turpināt"},
        {"HR", "Hrvatski",    "Bok",       "Nastavi"},
        {"BS", "Bosanski",    "Zdravo",    "Nastavi"},
        {"RO", "Română",      "Bună",      "Continuă"},
        {"SK", "Slovenčina",  "Dobrý deň", "Pokračovať"},
        {"SL", "Slovenščina", "Živjo",     "Nadaljuj"},
        {"TR", "Türkçe",      "Merhaba",   "Devam et"},
        {"FR", "Français",    "Bonjour",   "Continuer"},
        {"IT", "Italiano",    "Ciao",      "Continua"}
    };

    // cria a tabela (se não existir) e acrescenta os idiomas que faltem, sem mexer na escolha
    private static void prepararTabelaIdioma(Connection conn) throws SQLException {
        try (Statement st = conn.createStatement()) {
            st.executeUpdate("CREATE TABLE IF NOT EXISTS idioma ("
                    + "codigo TEXT PRIMARY KEY, "
                    + "nome TEXT NOT NULL, "
                    + "saudacao TEXT NOT NULL, "
                    + "continuar TEXT NOT NULL, "
                    + "escolhido INTEGER NOT NULL DEFAULT 0)");
        }
        String sql = "INSERT OR IGNORE INTO idioma (codigo, nome, saudacao, continuar) VALUES (?, ?, ?, ?)";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            for (String[] i : IDIOMAS) {
                ps.setString(1, i[0]);
                ps.setString(2, i[1]);
                ps.setString(3, i[2]);
                ps.setString(4, i[3]);
                ps.addBatch();
            }
            ps.executeBatch();
        }
    }

    // código do idioma escolhido (ex.: "PT"), ou null se ainda não foi escolhido (primeiro arranque).
    // Lança SQLException se a base de dados não abrir, para a app usar outra forma de guardar.
    public static String getIdiomaEscolhido() throws SQLException {
        try (Connection conn = getConnection()) {
            prepararTabelaIdioma(conn);
            try (Statement st = conn.createStatement();
                 ResultSet rs = st.executeQuery("SELECT codigo FROM idioma WHERE escolhido = 1 LIMIT 1")) {
                return rs.next() ? rs.getString("codigo") : null;
            }
        }
    }

    // marca o idioma escolhido (só uma linha fica com escolhido = 1)
    public static void setIdiomaEscolhido(String codigo) {
        try (Connection conn = getConnection()) {
            prepararTabelaIdioma(conn);
            try (PreparedStatement ps = conn.prepareStatement(
                    "UPDATE idioma SET escolhido = CASE WHEN codigo = ? THEN 1 ELSE 0 END")) {
                ps.setString(1, codigo);
                ps.executeUpdate();
            }
        } catch (SQLException e) {
            System.out.println("ERRO setIdiomaEscolhido(): " + e.getMessage());
        }
    }

    // todas as linhas da tabela: {codigo, nome, saudacao, continuar}, pela ordem em que foram inseridas
    public static java.util.List<String[]> getIdiomas() {
        java.util.List<String[]> lista = new java.util.ArrayList<>();
        try (Connection conn = getConnection()) {
            prepararTabelaIdioma(conn);
            try (Statement st = conn.createStatement();
                 ResultSet rs = st.executeQuery(
                         "SELECT codigo, nome, saudacao, continuar FROM idioma ORDER BY rowid")) {
                while (rs.next()) {
                    lista.add(new String[] { rs.getString(1), rs.getString(2), rs.getString(3), rs.getString(4) });
                }
            }
        } catch (SQLException e) {
            System.out.println("ERRO getIdiomas(): " + e.getMessage());
        }
        return lista;
    }

    // ===================== TEXTOS DA INTERFACE =====================
    // Texto: uma linha por texto (chave); Traducao: o texto de cada chave em cada idioma
    private static void prepararTabelasTraducao(Connection conn) throws SQLException {
        try (Statement st = conn.createStatement()) {
            st.executeUpdate("CREATE TABLE IF NOT EXISTS Texto ("
                    + "chave VARCHAR(45) NOT NULL PRIMARY KEY, "
                    + "descricao TEXT)");
            st.executeUpdate("CREATE TABLE IF NOT EXISTS Traducao ("
                    + "Codigo CHAR(2) NOT NULL, "
                    + "chave VARCHAR(45) NOT NULL, "
                    + "texto TEXT NOT NULL, "
                    + "PRIMARY KEY (Codigo, chave), "
                    + "FOREIGN KEY (Codigo) REFERENCES Idioma(Codigo) ON DELETE CASCADE ON UPDATE CASCADE, "
                    + "FOREIGN KEY (chave) REFERENCES Texto(chave) ON DELETE CASCADE ON UPDATE CASCADE)");
        }
    }

    // todos os textos de um idioma (ex.: "PT"): chave -> texto. Vazio se a base de dados falhar.
    public static java.util.Map<String, String> getTraducoes(String codigo) {
        java.util.Map<String, String> textos = new java.util.HashMap<>();
        try (Connection conn = getConnection()) {
            prepararTabelasTraducao(conn);
            try (PreparedStatement ps = conn.prepareStatement("SELECT chave, texto FROM Traducao WHERE Codigo = ?")) {
                ps.setString(1, codigo);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) textos.put(rs.getString(1), rs.getString(2));
                }
            }
        } catch (SQLException e) {
            System.out.println("ERRO getTraducoes(): " + e.getMessage());
        }
        return textos;
    }

    // ===================== GLOSSÁRIO (cópia do site para usar sem internet) =====================
    // glossario_atualizacao: cada vez que a app descarrega o glossário do site fica aqui uma linha (quando e quantas siglas)
    // glossario_cache: as siglas da última atualização; cada uma aponta para a atualização de onde veio (1:N)
    private static void prepararTabelasGlossario(Connection conn) throws SQLException {
        try (Statement st = conn.createStatement()) {
            st.executeUpdate("CREATE TABLE IF NOT EXISTS glossario_atualizacao ("
                    + "id INTEGER PRIMARY KEY AUTOINCREMENT, "
                    + "data TEXT NOT NULL DEFAULT (datetime('now', 'localtime')), "
                    + "total INTEGER NOT NULL DEFAULT 0)");
            st.executeUpdate("CREATE TABLE IF NOT EXISTS glossario_cache ("
                    + "id TEXT PRIMARY KEY, termo TEXT NOT NULL, cirilico TEXT, descricao TEXT, "
                    + "original TEXT, categoria TEXT, "
                    + "atualizacao_id INTEGER REFERENCES glossario_atualizacao(id) ON DELETE CASCADE)");

            // versão anterior da app (glossario_cache sem atualizacao_id + glossario_info): passa para o modelo novo
            boolean temColuna = false;
            try (ResultSet rs = st.executeQuery("PRAGMA table_info(glossario_cache)")) {
                while (rs.next()) if ("atualizacao_id".equalsIgnoreCase(rs.getString("name"))) temColuna = true;
            }
            if (!temColuna) st.executeUpdate("ALTER TABLE glossario_cache ADD COLUMN atualizacao_id INTEGER "
                    + "REFERENCES glossario_atualizacao(id) ON DELETE CASCADE");
            boolean temInfo;
            try (ResultSet rs = st.executeQuery("SELECT name FROM sqlite_master WHERE type = 'table' AND name = 'glossario_info'")) {
                temInfo = rs.next();
            }
            if (temInfo) {
                st.executeUpdate("INSERT INTO glossario_atualizacao (data, total) "
                        + "SELECT valor, (SELECT COUNT(*) FROM glossario_cache) FROM glossario_info "
                        + "WHERE chave = 'atualizado' AND EXISTS (SELECT 1 FROM glossario_cache)");
                st.executeUpdate("UPDATE glossario_cache SET atualizacao_id = (SELECT MAX(id) FROM glossario_atualizacao) "
                        + "WHERE atualizacao_id IS NULL");
                st.executeUpdate("DROP TABLE glossario_info");
            }
        }
    }

    // substitui a cópia guardada pela que veio do site: {id, termo, cirilico, descricao, original, categoria}
    // e regista a atualização (data e número de siglas)
    public static boolean guardarGlossario(java.util.List<String[]> termos) {
        try (Connection conn = getConnection()) {
            prepararTabelasGlossario(conn);
            conn.setAutoCommit(false);
            try (Statement st = conn.createStatement();
                 PreparedStatement nova = conn.prepareStatement(
                         "INSERT INTO glossario_atualizacao (total) VALUES (?)", Statement.RETURN_GENERATED_KEYS);
                 PreparedStatement ps = conn.prepareStatement(
                         "INSERT OR REPLACE INTO glossario_cache (id, termo, cirilico, descricao, original, categoria, atualizacao_id) "
                         + "VALUES (?, ?, ?, ?, ?, ?, ?)")) {
                nova.setInt(1, termos.size());
                nova.executeUpdate();
                long atualizacao;
                try (ResultSet k = nova.getGeneratedKeys()) {
                    if (!k.next()) throw new SQLException("sem id da atualização");
                    atualizacao = k.getLong(1);
                }
                st.executeUpdate("DELETE FROM glossario_cache");
                for (String[] t : termos) {
                    for (int i = 0; i < 6; i++) ps.setString(i + 1, i < t.length ? t[i] : null);
                    ps.setLong(7, atualizacao);
                    ps.addBatch();
                }
                ps.executeBatch();
                // só se guardam as últimas 20 atualizações (as siglas são sempre as da mais recente)
                st.executeUpdate("DELETE FROM glossario_atualizacao WHERE id NOT IN "
                        + "(SELECT id FROM glossario_atualizacao ORDER BY id DESC LIMIT 20)");
                conn.commit();
                return true;
            } catch (SQLException e) {
                conn.rollback();
                throw e;
            }
        } catch (SQLException e) {
            System.out.println("ERRO guardarGlossario(): " + e.getMessage());
            return false;
        }
    }

    // termos guardados {termo, cirilico, descricao, original, categoria}, por ordem alfabética
    public static java.util.List<String[]> getGlossario() {
        java.util.List<String[]> lista = new java.util.ArrayList<>();
        try (Connection conn = getConnection()) {
            prepararTabelasGlossario(conn);
            try (Statement st = conn.createStatement();
                 ResultSet rs = st.executeQuery("SELECT termo, cirilico, descricao, original, categoria "
                         + "FROM glossario_cache ORDER BY termo COLLATE NOCASE")) {
                while (rs.next()) lista.add(new String[]{rs.getString(1), rs.getString(2), rs.getString(3),
                        rs.getString(4), rs.getString(5)});
            }
        } catch (SQLException e) {
            System.out.println("ERRO getGlossario(): " + e.getMessage());
        }
        return lista;
    }

    // "2026-11-23 21:40:00" (hora deste computador) da atualização de onde vêm as siglas guardadas,
    // ou null se o glossário nunca foi descarregado
    public static String glossarioAtualizadoEm() {
        try (Connection conn = getConnection()) {
            prepararTabelasGlossario(conn);
            try (Statement st = conn.createStatement();
                 ResultSet rs = st.executeQuery("SELECT a.data FROM glossario_atualizacao a "
                         + "JOIN glossario_cache g ON g.atualizacao_id = a.id ORDER BY a.id DESC LIMIT 1")) {
                return rs.next() ? rs.getString(1) : null;
            }
        } catch (SQLException e) {
            System.out.println("ERRO glossarioAtualizadoEm(): " + e.getMessage());
            return null;
        }
    }
}
