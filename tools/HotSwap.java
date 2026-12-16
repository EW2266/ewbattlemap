import com.sun.jdi.Bootstrap;
import com.sun.jdi.ReferenceType;
import com.sun.jdi.VirtualMachine;
import com.sun.jdi.connect.AttachingConnector;
import com.sun.jdi.connect.Connector;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Pushes changed .class files into a running JVM over JDWP (RedefineClasses), so code changes apply without a restart.
 * Single-file program: {@code java HotSwap.java <host:port> <classes-root> <file.class>...} (file paths relative to the
 * classes root). Used by tools/hotswap.sh. Standard JVMs only accept changed method bodies; adding/removing methods or
 * fields (this includes adding a new lambda) needs a restart.
 * Exit codes: 0 all swapped, 3 some classes need a restart, 2 could not connect / bad arguments.
 */
public final class HotSwap {
    public static void main(String[] args) throws Exception {
        if (args.length < 3) {
            System.err.println("usage: java HotSwap.java <host:port> <classes-root> <file.class>...");
            System.exit(2);
        }
        String host = args[0].substring(0, args[0].lastIndexOf(':'));
        String port = args[0].substring(args[0].lastIndexOf(':') + 1);
        Path root = Path.of(args[1]);

        VirtualMachine vm;
        try {
            vm = attach(host, port);
        } catch (IOException e) {
            System.err.println("Cannot connect to the game at " + args[0] + " (" + e.getMessage() + ").");
            System.err.println("Is the game running with the debug JVM argument? See docs/dev-notes.md \"Hot-swap\".");
            System.exit(2);
            return;
        }
        int exit = 0;
        try {
            if (!vm.canRedefineClasses()) {
                System.err.println("This JVM does not allow class redefinition.");
                System.exit(2);
            }
            Map<ReferenceType, byte[]> redefine = new LinkedHashMap<>();
            List<String> notLoaded = new ArrayList<>();
            for (int i = 2; i < args.length; i++) {
                String rel = args[i].replace('\\', '/');
                String name = rel.substring(0, rel.length() - ".class".length()).replace('/', '.');
                byte[] bytes = Files.readAllBytes(root.resolve(rel));
                List<ReferenceType> loaded = vm.classesByName(name);
                if (loaded.isEmpty()) notLoaded.add(name);
                for (ReferenceType type : loaded) redefine.put(type, bytes);
            }
            if (!redefine.isEmpty()) {
                try {
                    vm.redefineClasses(redefine);
                    for (ReferenceType t : redefine.keySet()) System.out.println("swapped  " + t.name());
                } catch (UnsupportedOperationException | LinkageError e) {
                    // One structural change rejects the whole batch; retry one by one to say which classes.
                    for (Map.Entry<ReferenceType, byte[]> en : redefine.entrySet()) {
                        try {
                            vm.redefineClasses(Map.of(en.getKey(), en.getValue()));
                            System.out.println("swapped  " + en.getKey().name());
                        } catch (UnsupportedOperationException | LinkageError one) {
                            System.out.println("RESTART  " + en.getKey().name() + "  (" + one.getClass().getSimpleName()
                                + ": methods or fields added/removed; a standard JVM only swaps method bodies)");
                            exit = 3;
                        }
                    }
                }
            }
            for (String name : notLoaded) {
                // Not loaded yet: it would load the OLD version from the jar later, so this change needs a redeploy.
                System.out.println("RESTART  " + name + "  (not loaded in the game yet, or a new class)");
                exit = 3;
            }
        } finally {
            vm.dispose();
        }
        System.exit(exit);
    }

    private static VirtualMachine attach(String host, String port) throws Exception {
        for (AttachingConnector c : Bootstrap.virtualMachineManager().attachingConnectors()) {
            if (!"com.sun.jdi.SocketAttach".equals(c.name())) continue;
            Map<String, Connector.Argument> a = c.defaultArguments();
            a.get("hostname").setValue(host);
            a.get("port").setValue(port);
            a.get("timeout").setValue("5000");
            return c.attach(a);
        }
        throw new IOException("no socket attaching connector in this JVM");
    }
}
