package gitlet;

import java.io.File;
import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Set;

import static gitlet.Utils.*;

public class Remotes {
    private static final File REMOTES = join(Repository.GITLET_DIR, "remotes");

    public static void add(String name, String path) {
        File file = join(REMOTES, name);
        if (file.exists()) {
            System.out.println("A remote with that name already exists.");
            return;
        }
        REMOTES.mkdirs();
        writeContents(file, path);
    }

    public static void remove(String name) {
        File file = join(REMOTES, name);
        if (!file.exists()) {
            System.out.println("A remote with that name does not exist.");
            return;
        }
        file.delete();
    }

    private static File remote(String name) {
        File info = join(REMOTES, name);
        if (!info.isFile()) {
            return null;
        }
        String path = readContentsAsString(info).replace('/', File.separatorChar);
        File dir = new File(path);
        dir = dir.isAbsolute() ? dir : new File(Repository.CWD, path);
        return dir.isDirectory() ? dir : null;
    }

    private static void copyBlob(File from, File to, String id) {
        File source = join(from, "blobs", id);
        writeContents(join(to, "blobs", id), readContents(source));
    }

    private static void transfer(File from, File to, String id) {
        if (id == null || join(to, "commits", id).exists()) {
            return;
        }
        File source = join(from, "commits", id);
        Commit c = readObject(source, Commit.class);
        transfer(from, to, c.getParentId());
        transfer(from, to, c.getSecondParentId());
        for (String blob : c.getBlobs().values()) {
            copyBlob(from, to, blob);
        }
        writeContents(join(to, "commits", id), readContents(source));
    }

    private static boolean contains(String head, String target) {
        ArrayDeque<String> pending = new ArrayDeque<>();
        Set<String> seen = new HashSet<>();
        pending.add(head);
        while (!pending.isEmpty()) {
            String id = pending.remove();
            if (!seen.add(id)) {
                continue;
            }
            if (id.equals(target)) {
                return true;
            }
            Commit c = readObject(join(Repository.COMMITS_DIR, id), Commit.class);
            if (c.getParentId() != null) {
                pending.add(c.getParentId());
            }
            if (c.getSecondParentId() != null) {
                pending.add(c.getSecondParentId());
            }
        }
        return false;
    }

    public static boolean fetch(String name, String branch) {
        File dir = remote(name);
        if (dir == null) {
            System.out.println("Remote directory not found.");
            return false;
        }
        File ref = join(dir, "branches", branch);
        if (!ref.isFile()) {
            System.out.println("That remote does not have that branch.");
            return false;
        }
        String head = readContentsAsString(ref);
        transfer(dir, Repository.GITLET_DIR, head);
        File local = join(Repository.BRANCHES_DIR, name, branch);
        local.getParentFile().mkdirs();
        writeContents(local, head);
        return true;
    }

    public static void pull(String name, String branch) {
        if (fetch(name, branch)) {
            Repository.merge(name + "/" + branch);
        }
    }

    public static void push(String name, String branch) {
        File dir = remote(name);
        if (dir == null) {
            System.out.println("Remote directory not found.");
            return;
        }
        File ref = join(dir, "branches", branch);
        String current = readContentsAsString(join(Repository.GITLET_DIR, "HEAD"));
        String head = readContentsAsString(join(Repository.BRANCHES_DIR, current));
        if (ref.isFile() && !contains(head, readContentsAsString(ref))) {
            System.out.println("Please pull down remote changes before pushing.");
            return;
        }
        transfer(Repository.GITLET_DIR, dir, head);
        ref.getParentFile().mkdirs();
        writeContents(ref, head);
    }
}
