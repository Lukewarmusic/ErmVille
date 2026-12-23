import java.io.*;
import java.net.URI;
import java.nio.file.*;
import java.util.*;
import java.security.MessageDigest;
import javax.tools.ToolProvider;

/** Bootstrap a checkout using a stock JDK. The packaged edition skips this step. */
class Setup {
    static final String VERSION = "3.3.6";
    static final Properties sums = new Properties();
    static boolean verified(Path jar) throws Exception {
        if (!Files.exists(jar)) return false;
        var digest = MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(jar));
        return HexFormat.of().formatHex(digest).equals(sums.getProperty(jar.getFileName().toString()));
    }
    static Path dependency(String name, String suffix) throws Exception {
        String file = name + "-" + VERSION + suffix + ".jar";
        Path jar = Path.of("lib",file);
        if (!verified(jar)) {
            System.out.println("Downloading " + file);
            String url = "https://repo.maven.apache.org/maven2/org/lwjgl/"+name+"/"+VERSION+"/"+file;
            Path tmp = Files.createTempDirectory(jar.getParent(),"setup");
            Path target = tmp.resolve(file);
            try {
                var source = URI.create(url).toURL().openConnection();
                source.setConnectTimeout(15000);
                source.setReadTimeout(45000);
                try (var in = source.getInputStream()) { Files.copy(in,target); }
                catch (IOException problem) {
                    // curl also honors system proxy settings used on managed networks.
                    Files.deleteIfExists(target);
                    try {
                        int rc = new ProcessBuilder("curl","-fsSL","--max-time","90","--retry","2","-o",target.toString(),url)
                                .inheritIO().start().waitFor();
                        if(rc!=0) throw new IOException("curl exited with "+rc);
                    } catch (IOException fallback) {
                        problem.addSuppressed(fallback);
                        throw problem;
                    }
                }
                if (!verified(target)) throw new IOException("Checksum mismatch for " + file);
                Files.move(target,jar,StandardCopyOption.REPLACE_EXISTING);
            } finally {
                Files.deleteIfExists(target);
                Files.deleteIfExists(tmp);
            }
        }
        return jar;
    }
    public static void main(String[] args) throws Exception {
        var compiler = ToolProvider.getSystemJavaCompiler();
        if (Runtime.version().feature()<21 || compiler==null)
            throw new IllegalStateException("Please install a JDK 21 or newer from https://adoptium.net/");
        String os = System.getProperty("os.name"), arch = System.getProperty("os.arch");
        boolean mac = os.startsWith("Mac"), win = os.startsWith("Windows");
        String platform = mac ? (arch.equals("aarch64")?"macos-arm64":"macos") : win?"windows":"linux";
        if (!mac && !arch.equals("amd64") && !arch.equals("x86_64"))
            throw new IllegalStateException("Use a 64-bit x86 JDK on Windows or Linux.");
        Files.createDirectories(Path.of("lib"));
        Files.createDirectories(Path.of("build/local"));
        try (var in = Files.newInputStream(Path.of("libraries.properties"))) { sums.load(in); }
        var cp = new StringJoiner(File.pathSeparator);
        for (var name : List.of("lwjgl","lwjgl-glfw","lwjgl-opengl")) {
            cp.add(dependency(name,"").toString());
            cp.add(dependency(name,"-natives-"+platform).toString());
        }
        System.out.println("Building ErmVille 3D: Lukewarm Mine and Build Simulator...");
        var options = new ArrayList<>(List.of("-encoding","UTF-8","-cp",cp.toString(),"-d","build/local"));
        try (var files = Files.list(Path.of("src"))) {
            files.map(Path::toString).filter(s->s.endsWith(".java")).forEach(options::add);
        }
        if (compiler.run(null,null,null,options.toArray(String[]::new))!=0) System.exit(1);
        var cmd = new ArrayList<String>();
        cmd.add(Path.of(System.getProperty("java.home"),"bin",win?"java.exe":"java").toString());
        if (mac) cmd.add("-XstartOnFirstThread");
        cmd.addAll(List.of("-Djava.awt.headless=true","-cp",cp.add("build/local").add("assets").toString(),List.of(args).contains("--pc-check")?"PcCheck":"ErmVille"));
        cmd.addAll(List.of(args));
        System.exit(new ProcessBuilder(cmd).inheritIO().start().waitFor());
    }
}
