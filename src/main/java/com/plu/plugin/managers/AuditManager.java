package com.plu.plugin.managers;

import com.plu.plugin.Main;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * 轻量审计日志：每次管理操作追加一行到 audit.log（制表符分隔），后台按行读取最近记录。
 * 不依赖数据库，YAML / 任意数据库后端下都可用。
 */
public class AuditManager {

    private static final int MAX_LINES = 5000;

    private final Main plugin;
    private final File file;

    public AuditManager(Main plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "audit.log");
    }

    public synchronized void log(String actor, String action, String target, String detail) {
        String line = System.currentTimeMillis() + "\t" + clean(actor) + "\t" + clean(action)
                + "\t" + clean(target) + "\t" + clean(detail);
        try {
            if (file.exists() && file.length() > 1_000_000) trim();
            Files.write(file.toPath(), Collections.singletonList(line), StandardCharsets.UTF_8,
                    StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (IOException e) {
            plugin.getLogger().warning("Failed to write audit log: " + e.getMessage());
        }
    }

    /** 最近 limit 条，最新在前；每项为 [time, actor, action, target, detail]。 */
    public synchronized List<String[]> recent(int limit) {
        List<String[]> out = new ArrayList<>();
        if (!file.exists()) return out;
        try {
            for (String line : Files.readAllLines(file.toPath(), StandardCharsets.UTF_8)) {
                String[] p = line.split("\t", -1);
                if (p.length < 5) continue;
                out.add(p);
            }
        } catch (IOException e) {
            plugin.getLogger().warning("Failed to read audit log: " + e.getMessage());
        }
        Collections.reverse(out);
        int n = Math.max(1, limit);
        return out.size() > n ? new ArrayList<>(out.subList(0, n)) : out;
    }

    /** 清空审计日志（清空动作本身也会被记录）。 */
    public synchronized void clear() {
        try {
            Files.deleteIfExists(file.toPath());
        } catch (IOException e) {
            plugin.getLogger().warning("Failed to clear audit log: " + e.getMessage());
        }
        log("web", "清空审计日志", "-", "");
    }

    private void trim() throws IOException {
        List<String> lines = Files.readAllLines(file.toPath(), StandardCharsets.UTF_8);
        int keep = Math.max(0, lines.size() - MAX_LINES / 2);
        Files.write(file.toPath(), lines.subList(keep, lines.size()), StandardCharsets.UTF_8);
    }

    private static String clean(String s) {
        if (s == null) return "";
        return s.replace('\t', ' ').replace('\n', ' ').replace('\r', ' ');
    }
}
