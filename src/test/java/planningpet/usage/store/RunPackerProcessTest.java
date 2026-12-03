package planningpet.usage.store;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.channels.FileChannel;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** 다른 프로세스의 실행 파일 줄이기(06 37번 T-USE-10). 새 JVM을 켜고 강제로 끈다. 창을 열지 않는다. */
class RunPackerProcessTest {
    private static final String TEXT = RunPackerTest.HEAD + "{\"seq\":1,\"e\":\"x\"}\n".repeat(20_000) + RunPackerTest.END;
    @TempDir
    Path folder;
    private final List<Process> started = new ArrayList<>();

    @AfterEach
    void stop() throws InterruptedException {
        for (Process p : started) {
            p.destroyForcibly().waitFor();
        }
    }

    private Process start(String what) throws IOException {
        String java = Path.of(System.getProperty("java.home"), "bin", "java").toString();
        Process p = new ProcessBuilder(java, "-Djava.awt.headless=true", "-cp", System.getProperty("java.class.path"), Child.class.getName(),
                folder.toString(), what).redirectError(ProcessBuilder.Redirect.DISCARD).start();
        started.add(p);
        return p;
    }

    private static BufferedReader out(Process p) { return new BufferedReader(new InputStreamReader(p.getInputStream())); }

    private static void kill(Process p) throws InterruptedException {
        p.toHandle().destroyForcibly();
        p.waitFor();
    }

    private Path run(int i) throws IOException {
        return Files.writeString(folder.resolve("run-20261204T" + (10 + i) + "0000Z-r.jsonl"), TEXT);
    }

    private int pack() {
        RunPacker packer = new RunPacker(folder, folder.resolve("own"), "me", new RunFile.Disk());
        int n = 0;
        while (packer.next(() -> false)) {
            n++;
        }
        return n;
    }

    private List<String> names() throws IOException {
        try (Stream<Path> all = Files.list(folder)) {
            return all.map(p -> p.getFileName().toString()).sorted().toList();
        }
    }

    private void onlyPacked(Path run) throws IOException {
        Path gz = run.resolveSibling(run.getFileName() + ".gz");
        assertEquals(List.of(gz.getFileName().toString()), names());
        assertArrayEquals(TEXT.getBytes(), RunPackerTest.unzip(gz));
        Files.delete(gz);
    }

    /** 켜져 있는 실행의 파일은 그대로이고, 강제로 꺼지면 줄인다. */
    @Test
    void liveRunStays() throws Exception {
        Process live = start("run");
        assertEquals("at", out(live).readLine());
        List<String> before = names();
        assertEquals(0, pack());
        assertEquals(before, names());
        kill(live);
        assertEquals(1, pack());
        assertEquals(1, names().stream().filter(n -> n.endsWith(".jsonl.gz")).count());
    }

    /** 어느 단계에서 강제로 꺼져도 원본이 남고, 다음에 켠 앱이 줄인 것 하나로 만든다. */
    @Test
    void killedAtAnyStep() throws Exception {
        for (String step : List.of("zip", "link", "linked", "delete")) {
            Path run = run(0);
            Process other = start(step);
            assertEquals("at", out(other).readLine(), step);
            kill(other);
            assertEquals(TEXT, Files.readString(run), step);
            assertEquals(1, pack(), step);
            onlyPacked(run);
        }
    }

    /** 다른 앱이 줄이는 파일은 건드리지 않는다. 그 앱이 이어서 끝낸다. */
    @Test
    void anotherAppIsPacking() throws Exception {
        for (String step : List.of("zip", "linked", "delete")) {
            Path run = run(0);
            Process other = start(step);
            BufferedReader out = out(other);
            assertEquals("at", out.readLine(), step);
            List<String> before = names();
            assertEquals(0, pack(), step);
            assertEquals(before, names(), step);
            assertEquals(TEXT, Files.readString(run), step);
            other.getOutputStream().write('\n');
            other.getOutputStream().flush();
            assertEquals("1", out.readLine(), step);
            onlyPacked(run);
        }
    }

    /** 앱 넷이 함께 줄여도 파일마다 한 번이고 글이 같다. */
    @Test
    void appsTogether() throws Exception {
        List<Path> runs = new ArrayList<>();
        for (int i = 0; i < 12; i++) {
            runs.add(run(i));
        }
        List<Process> apps = List.of(start("pack"), start("pack"), start("pack"), start("pack"));
        int sum = 0;
        for (Process p : apps) {
            sum += Integer.parseInt(out(p).readLine());
        }
        assertEquals(12, sum);
        assertEquals(runs.stream().map(r -> r.getFileName() + ".gz").toList(), names());
        for (Path r : runs) {
            assertArrayEquals(TEXT.getBytes(), RunPackerTest.unzip(r.resolveSibling(r.getFileName() + ".gz")));
        }
    }

    /** 새 JVM. run은 실행 파일을 열고 기다린다. 나머지는 줄이며, 그 단계에서 "at"을 찍고 한 글자를 기다린 뒤 줄인 수를 찍는다. */
    static final class Child {
        public static void main(String[] args) throws IOException {
            Path folder = Path.of(args[0]);
            if (args[1].equals("run")) {
                RunFile run = new RunFile(folder, "live", ZonedDateTime.now(), new RunInfo("1.0.4", "macos", "jar", false), new RunFile.Disk());
                run.write(List.of());
                at();
                return;
            }
            RunPacker packer = new RunPacker(folder, folder.resolve("own"), "child", new RunFile.Disk()) {
                @Override
                void zip(FileChannel from, Path to) throws IOException {
                    super.zip(from, to);
                    step("zip");
                }

                @Override
                void link(Path gz, Path tmp) throws IOException {
                    step("link");
                    super.link(gz, tmp);
                    step("linked");
                }

                @Override
                void delete(Path file) throws IOException {
                    step("delete");
                    super.delete(file);
                }

                private void step(String here) throws IOException {
                    if (here.equals(args[1])) {
                        at();
                    }
                }
            };
            int n = 0;
            while (packer.next(() -> false)) {
                n++;
            }
            System.out.println(n);
        }

        private static void at() throws IOException {
            System.out.println("at");
            System.out.flush();
            System.in.read();
        }
    }
}
