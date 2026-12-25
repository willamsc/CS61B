package gitlet;

import java.io.File;
import java.util.*;
import java.text.SimpleDateFormat;

import static gitlet.Utils.*;


/**
 * Represents a gitlet repository.
 *
 * @author wiilamsc
 */
public class Repository {

    /**
     * The current working directory.
     */
    public static final File CWD = new File(System.getProperty("user.dir"));
    /**
     * The .gitlet directory.
     */
    public static final File GITLET_DIR = join(CWD, ".gitlet");

    public static final File COMMITS_DIR = join(GITLET_DIR, "commits");

    public static final File BRANCHES_DIR = join(GITLET_DIR, "branches");

    public static final File BLOBS_DIR = join(GITLET_DIR, "blobs");

    public static final File STAGE_FILE = join(GITLET_DIR, "stage");

    /*  fill in the rest of this class. */
    public static void init() {
        // Check whether the .gitlet directory exist
        if (GITLET_DIR.exists()) {
            System.out.println(
                    "A Gitlet version-control system already exists in the current directory."
            );
            return;
        }

        // create the .gitlet directory
        GITLET_DIR.mkdir();
        COMMITS_DIR.mkdir();
        BRANCHES_DIR.mkdir();
        BLOBS_DIR.mkdir();

        // 创建 initialCommit，并将其保存到磁盘。
        Commit initialCommit = new Commit();
        saveCommit(initialCommit);

        // 创建 master 并将其保存下来
        File masterFile = Utils.join(BRANCHES_DIR, "master");
        Utils.writeContents(masterFile, initialCommit.getId());

        // 创建 HEAD 并保存下来
        File headFile = Utils.join(GITLET_DIR, "HEAD");
        Utils.writeContents(headFile, "master");

        //创建 stage 并保存下来
        Stage stage = new Stage();
        writeObject(STAGE_FILE, stage);
    }

    private static void saveCommit(Commit commit) {
        // TODO
        String commitId = commit.getId();
        File commitFile = Utils.join(COMMITS_DIR, commitId);
        Utils.writeObject(commitFile, commit);
    }

    public static void add(String fileName) {
        /**
         1、检查目标文件是否存在*/
        File targetFile = join(CWD, fileName);
        if (!targetFile.isFile()) {
            System.out.println("File does not exist.");
            return;
        }

        /**
         *目标文件存在，通过文件内容生成对应的文件名*/
        byte[] content = Utils.readContents(targetFile);
        String blobId = Utils.sha1(content);

        /**
         * 实现保存blob文件
         * 1、先检查文件是否存在
         * 2、如果文件存在则保持原样，不存在则开始创建*/
        File blobFile = join(BLOBS_DIR, blobId);
        if (!blobFile.isFile()) {
            writeContents(blobFile, content);
        }

        /**获取当前commit的blobId 和当前 add 的 blobId 做对比，如果两者相同则需要取消暂存，因为内容并没有发生改变，如果不同则需要把文件内容提交暂存区。*/
        Commit currentCommit = getCurrentCommit();
        String trackedBlobId = currentCommit.getBlobId(fileName);
        Stage stage = loadStage();
        if (blobId.equals(trackedBlobId)) {
            stage.unStage(fileName);
        } else {
            stage.add(fileName, blobId);
        }
        stage.unStageRemoval(fileName);
        saveStage(stage);

    }

    /**
     * commit 函数
     */
    public static void commit(String message) {

        //  检查 message 是否为空
        // 如果为空，输出错误信息并 return
        if (message.trim().isEmpty()) {
            System.out.println("Please enter a commit message.");
            return;
        }

        Stage stage = loadStage();
        if (stage.isEmpty()) {
            System.out.println("No changes added to the commit.");
            return;
        }

        /**获取父 commit 的blob*/
        Commit parentCommit = getCurrentCommit();
        HashMap<String, String> newBlobs = parentCommit.getBlobs();

        newBlobs.putAll(stage.getAdditions());

        for (String fileName : stage.getRemoval()) {
            // 根据 fileName 删除 newBlobs 中的映射
            newBlobs.remove(fileName);
        }

        /**保存 当前commit*/
        String parentId = getCurrentCommitId();
        Commit newCommit = new Commit(message, parentId, newBlobs);
        saveCommit(newCommit);

        /**更新当前 branch 所指向的commit*/
        String currentBranch = getCurrentBranch();
        File branchFile = join(BRANCHES_DIR, currentBranch);

        String newCommitId = newCommit.getId();
        writeContents(branchFile, newCommitId);

        /**清除暂存区*/
        saveStage(new Stage());
    }

    /**
     * rm 方法
     */
    public static void rm(String fileName) {

        /** 加载暂存区和当前 commit */
        Stage stage = loadStage();
        Commit currentCommit = getCurrentCommit();

        if (!stage.isStagedForAddition(fileName) && currentCommit.getBlobId(fileName) == null) {
            System.out.println("No reason to remove the file.");
            return;
        }

        /**取消被删除文件在暂存区的添加暂存*/
        if (stage.isStagedForAddition(fileName)) {
            stage.unStage(fileName);
        }

        /**1、检查被删除文件是否被当前 commit 追踪
         * 2、标记文件在下一次 Commit 中不再被追踪
         * 3、并将该文件从当前工作目录下删除*/

        if (currentCommit.getBlobId(fileName) != null) {
            stage.stageRemoval(fileName);

            File targetFile = join(CWD, fileName);

            // 使用 restrictedDelete 删除 targetFile
            restrictedDelete(targetFile);
        }

        saveStage(stage);

    }


    public static void log() {
        String commitId = getCurrentCommitId();

        while (commitId != null) {
            Commit commit = getCommitById(commitId);

            printCommit(commitId, commit);

            commitId = commit.getParentId();
        }
    }

    public static void globalLog() {
        for (String commitId : plainFilenamesIn(COMMITS_DIR)) {
            Commit commit = getCommitById(commitId);
            printCommit(commitId, commit);
        }
    }


    public static Commit getCommitById(String commitId) {
        // 1. 根据 commitId 找到对应的文件
        File commit = join(COMMITS_DIR, commitId);

        // 2. 使用 readObject() 读取 Commit
        Commit commitContent = readObject(commit, Commit.class);

        // 3. 返回 Commit 对象
        return commitContent;
    }


    public static void find(String message) {
        List<String> commitFiles = plainFilenamesIn(COMMITS_DIR);

        boolean found = false;

        for (String commitId : commitFiles) {
            Commit commit = getCommitById(commitId);

            if (commit.getMessage().equals(message)) {
                System.out.println(commitId);
                found = true;
            }
        }

        if (!found) {
            System.out.println("Found no commit with that message.");
        }
    }


    public static void status() {

        printBranches();

        System.out.println("=== Staged Files ===");

        Stage stage = loadStage();
        HashMap<String, String> additions = stage.getAdditions();

        printStagedFiles(additions);


        System.out.println("=== Removed Files ===");

// 1. 获取 stage 的 removal 集合
        HashSet<String> removal = stage.getRemoval();

// 2. 使用 TreeSet 按字典序排序
        TreeSet<String> removals = new TreeSet<>(removal);

// 3. 使用增强 for 循环输出文件名
        for (String removalName : removals) {
            System.out.println(removalName);
        }

        System.out.println();

        System.out.println("=== Modifications Not Staged For Commit ===");
        HashMap<String, String> tracked = getCurrentCommit().getBlobs();
        TreeSet<String> changes = new TreeSet<>();
        for (String name : additions.keySet()) {
            File working = join(CWD, name);
            if (!working.isFile()) {
                changes.add(name + " (deleted)");

            } else if (!Utils.sha1(Utils.readContents(working)).equals(additions.get(name))) {
                changes.add(name + " (modified)");
            }
        }
        for (String name : tracked.keySet()) {
            if (additions.containsKey(name) || removal.contains(name)) {
                continue;
            }
            File working = join(CWD, name);
            if (!working.isFile()) {
                changes.add(name + " (deleted)");
            } else if (!Utils.sha1(Utils.readContents(working)).equals(tracked.get(name))) {
                changes.add(name + " (modified)");
            }
        }
        for (String change : changes) {
            System.out.println(change);
        }
        System.out.println();
        System.out.println("=== Untracked Files ===");
        for (String name : plainFilenamesIn(CWD)) {
            if (!additions.containsKey(name)
                    && (!tracked.containsKey(name) || removal.contains(name))) {
                System.out.println(name);
            }
        }
        System.out.println();
    }

    private static void printStagedFiles(HashMap<String, String> additions) {
        TreeSet<String> sortedFiles =
                new TreeSet<>(additions.keySet());

//  遍历 sortedFiles，逐行输出文件名
        for (String files : sortedFiles) {
            System.out.println(files);
        }

        System.out.println();
    }

    private static void printBranches() {
        System.out.println("=== Branches ===");

        String currentBranch = getCurrentBranch();
        List<String> branches = plainFilenamesIn(BRANCHES_DIR);

        for (String branch : branches) {
            if (branch.equals(currentBranch)) {
                System.out.println("*" + branch);
            } else {
                System.out.println(branch);
            }
        }

        System.out.println();
    }


    private static boolean validateMerge(String branchName) {
        Stage stage = loadStage();
        if (!stage.getAdditions().isEmpty() || !stage.getRemoval().isEmpty()) {
            System.out.println("You have uncommitted changes.");
            return false;
        }
        if (!join(BRANCHES_DIR, branchName).isFile()) {
            System.out.println("A branch with that name does not exist.");
            return false;
        }
        if (getCurrentBranch().equals(branchName)) {
            System.out.println("Cannot merge a branch with itself.");
            return false;
        }
        return true;
    }    // merge 方法

    public static void merge(String branchName) {

        if (!validateMerge(branchName)) {
            return;
        }
        File targetBranch = join(BRANCHES_DIR, branchName);
        String currentBranch = getCurrentBranch();

        String currentCommitId = getCurrentCommitId();
        String targetCommitId = readContentsAsString(targetBranch);
        String splitCommitId = findSplitPoint(
                currentCommitId, targetCommitId);

        Commit currentCommit = getCommitById(currentCommitId);
        Commit targetCommit = getCommitById(targetCommitId);
        Commit splitCommit = getCommitById(splitCommitId);

        HashMap<String, String> currentBlobs = currentCommit.getBlobs();
        HashMap<String, String> targetBlobs = targetCommit.getBlobs();
        HashMap<String, String> splitBlobs = splitCommit.getBlobs();

        // 5. 判断目标分支是否为当前分支的祖先
        if (targetCommitId.equals(splitCommitId)) {
            System.out.println(
                    "Given branch is an ancestor of the current branch.");
            return;
        }

        // 6. 处理 Fast-forward
        if (currentCommitId.equals(splitCommitId)) {

            if (hasUntrackedConflict(
                    currentBlobs.keySet(), targetBlobs.keySet())) {

                System.out.println(
                        "There is an untracked file in the way; "
                                + "delete it, or add and commit it first.");
                return;
            }

            reset(targetCommitId);

            System.out.println("Current branch fast-forwarded.");
            return;
        }

        // 7. 收集三个 Commit 中所有的文件名
        HashSet<String> allFiles = new HashSet<>();

        allFiles.addAll(currentBlobs.keySet());
        allFiles.addAll(targetBlobs.keySet());
        allFiles.addAll(splitBlobs.keySet());

        // 8. 第一次遍历：收集所有即将写入的文件
        HashSet<String> filesToWrite =
                filesToWriteForMerge(allFiles, splitBlobs, currentBlobs, targetBlobs);

        // 9. 统一检查未追踪文件冲突
        if (hasUntrackedConflict(
                currentBlobs.keySet(), filesToWrite)) {

            System.out.println(
                    "There is an untracked file in the way; "
                            + "delete it, or add and commit it first.");
            return;
        }

        // 10. 第二次遍历：执行三方合并
        boolean hasConflict =
                mergeFiles(allFiles, splitBlobs, currentBlobs, targetBlobs, targetCommit);

        // 11. 重新加载暂存区
        finishMerge(branchName, currentCommit, currentBranch, currentCommitId, targetCommitId);

        // 16. 输出合并冲突提示
        if (hasConflict) {
            System.out.println("Encountered a merge conflict.");
        }
    }

    private static void finishMerge(String branchName,
        Commit currentCommit, String currentBranch, String currentCommitId, String targetCommitId) {
        Stage mergedStage = loadStage();


        // 12. 根据当前 Commit 和暂存区构建新的文件快照
        HashMap<String, String> newBlobs = currentCommit.getBlobs();

        // 应用新增和修改
        newBlobs.putAll(mergedStage.getAdditions());

        // 应用删除
        for (String fileName : mergedStage.getRemoval()) {
            newBlobs.remove(fileName);
        }

        // 13. 创建具有两个父节点的 Merge Commit
        String message = "Merged " + branchName
                + " into " + currentBranch + ".";

        Commit mergeCommit = new Commit(
                message,
                currentCommitId,
                targetCommitId,
                newBlobs
        );

        // 将 Merge Commit 保存到磁盘
        saveCommit(mergeCommit);

        // 14. 更新当前分支指针
        File currentBranchFile = join(BRANCHES_DIR, currentBranch);

        writeContents(currentBranchFile, mergeCommit.getId());

        // 15. 清空暂存区
        saveStage(new Stage());
    }

    private static boolean mergeFiles(
            HashSet<String> allFiles, HashMap<String, String> splitBlobs,
            HashMap<String, String> currentBlobs, HashMap<String, String> targetBlobs,
            Commit targetCommit) {
        boolean hasConflict = false;

        for (String fileName : allFiles) {

            String splitBlobId = splitBlobs.get(fileName);
            String currentBlobId = currentBlobs.get(fileName);
            String targetBlobId = targetBlobs.get(fileName);

            boolean currentChanged =
                    !Objects.equals(currentBlobId, splitBlobId);

            boolean targetChanged =
                    !Objects.equals(targetBlobId, splitBlobId);

            boolean sameResult =
                    Objects.equals(currentBlobId, targetBlobId);

            if (!currentChanged && targetChanged) {

                // 采用 Target 的文件状态
                if (targetBlobId == null) {

                    // 删除文件并暂存删除
                    rm(fileName);

                } else {

                    // 恢复目标文件并暂存添加
                    restoreFile(targetCommit, fileName);
                    add(fileName);
                }

            } else if (currentChanged && targetChanged
                    && !sameResult) {

                // 生成冲突文件并暂存
                writeConflictFile(
                        currentBlobId, targetBlobId, fileName);

                hasConflict = true;
            }
        }
        return hasConflict;
    }

    private static HashSet<String> filesToWriteForMerge(
            HashSet<String> allFiles, HashMap<String, String> splitBlobs,
            HashMap<String, String> currentBlobs, HashMap<String, String> targetBlobs) {
        HashSet<String> filesToWrite = new HashSet<>();

        for (String fileName : allFiles) {

            String splitBlobId = splitBlobs.get(fileName);
            String currentBlobId = currentBlobs.get(fileName);
            String targetBlobId = targetBlobs.get(fileName);

            boolean currentChanged =
                    !Objects.equals(currentBlobId, splitBlobId);

            boolean targetChanged =
                    !Objects.equals(targetBlobId, splitBlobId);

            boolean sameResult =
                    Objects.equals(currentBlobId, targetBlobId);

            // 采用目标分支新增或修改的文件
            if (!currentChanged && targetChanged
                    && targetBlobId != null) {

                filesToWrite.add(fileName);

            } else if (currentChanged && targetChanged
                    && !sameResult) {

                // 发生合并冲突，需要写入冲突文件
                filesToWrite.add(fileName);
            }
        }
        return filesToWrite;
    }

// merge 的工具方法

    /**
     * 生成包含两个分支内容及冲突标记的文件，
     * 将其写入工作目录并暂存。
     *
     * @param currentBlobId 当前分支的 Blob ID，可为 null
     * @param targetBlobId  目标分支的 Blob ID，可为 null
     * @param fileName      发生合并冲突的文件名
     */
    private static void writeConflictFile(
            String currentBlobId,
            String targetBlobId,
            String fileName
    ) {

        // 读取blob 中的内容
        String currentContent = readBlobContent(currentBlobId);
        String targetContent = readBlobContent(targetBlobId);

        // 拼接冲突文件内容
        String conflictContent = "<<<<<<< HEAD\n"
                + currentContent
                + "=======\n"
                + targetContent
                + ">>>>>>>\n";

        // 将冲突内容写入工作目录
        File targetFile = join(CWD, fileName);
        writeContents(targetFile, conflictContent);
        // 暂存冲突文件
        add(fileName);
    }

    /**
     * 根据 Blob ID 读取文件内容。
     *
     * @param blobId 文件对应的 Blob ID
     * @return Blob 保存的文件内容；若 Blob ID 为 null，则返回空字符串
     */
    private static String readBlobContent(String blobId) {
        if (blobId == null) {
            return "";
        }
        File file = join(BLOBS_DIR, blobId);
        return readContentsAsString(file);
    }

    // 寻找父节点
    private static HashSet<String> getAncestors(String commitId) {
        HashSet<String> ancestors = new HashSet<>();
        collectAncestors(commitId, ancestors);
        return ancestors;
    }

    //辅助函数，具体寻找父节点。
    private static void collectAncestors(String commitId, HashSet<String> ancestors) {
        // 1、递归的终止条件
        if (commitId == null || ancestors.contains(commitId)) {
            return;
        }

        // 将当前的 commitId 加入 ancestors
        ancestors.add(commitId);

        // 获取当前的commit 对象
        Commit currentCommit = getCommitById(commitId);

        //递归访问第一父节点
        collectAncestors(currentCommit.getParentId(), ancestors);

        //递归访问第二父节点
        collectAncestors(currentCommit.getSecondParentId(), ancestors);
    }

    private static String findSplitPoint(String currentCommitId, String targetCommitId) {
        HashSet<String> currentAncestors = getAncestors(currentCommitId);
        HashSet<String> targetAncestors = getAncestors(targetCommitId);

        HashSet<String> commonAncestors = new HashSet<>();

        //  找出所有共同祖先
        for (String commit : currentAncestors) {
            if (targetAncestors.contains(commit)) {
                commonAncestors.add(commit);
            }
        }
        //  从共同祖先中筛选出分叉点
        HashSet<String> candidates = new HashSet<>(commonAncestors);

        for (String commitId : commonAncestors) {
            HashSet<String> ancestors = getAncestors(commitId);

            // 1. 将 ancestors 转换为严格祖先集合
            ancestors.remove(commitId);
            // 2. 从 candidates 中删除这些严格祖先
            candidates.removeAll(ancestors);
        }

        return candidates.iterator().next();
    }

    public static void checkoutFile(String fileName) {
        // 1. 获取当前 Commit
        Commit commit = getCurrentCommit();

        // 2. 调用 restoreFile() 恢复指定文件
        restoreFile(commit, fileName);
    }

    public static void checkoutFileFromCommit(
            String commitId, String fileName) {

        String fullId = resolveCommitId(commitId);

        if (fullId == null) {
            System.out.println("No commit with that id exists.");
            return;
        }


        // 1. 根据 commitId 读取 Commit
        Commit commit = getCommitById(fullId);

        // 2. 调用 restoreFile() 恢复文件
        restoreFile(commit, fileName);
    }


    public static void checkoutBranch(String branchName) {
        File branchFile = join(BRANCHES_DIR, branchName);

        // 检查分支是否存在
        if (!branchFile.isFile()) {
            System.out.println("No such branch exists.");
            return;
        }

        // 检查当前分支是否就是需要切换的目标分支
        String currentBranch = getCurrentBranch();

        if (currentBranch.equals(branchName)) {
            System.out.println("No need to checkout the current branch.");
            return;
        }

        // 读取目标分支指向的 Commit ID
        String targetCommitId = readContentsAsString(branchFile);

        // 加载目标 Commit
        Commit targetCommit = getCommitById(targetCommitId);


        Commit currentCommit = getCurrentCommit();

        HashMap<String, String> currentBlobs = currentCommit.getBlobs();

        HashMap<String, String> targetBlobs = targetCommit.getBlobs();

        if (hasUntrackedConflict(currentBlobs.keySet(), targetBlobs.keySet())) {
            System.out.println("There is an untracked file in the way; "
                    + "delete it, or add and commit it first.");
            return;
        }

        // 恢复目标commit的代码到当前工作目录
        for (String fileName : targetBlobs.keySet()) {
            restoreFile(targetCommit, fileName);
        }

        for (String fileName : currentBlobs.keySet()) {
            //  判断目标 Commit 是否追踪该文件

            //  如果没有追踪，则从工作目录删除该文件
            if (!targetBlobs.containsKey(fileName)) {
                File file = join(CWD, fileName);
                restrictedDelete(file);
            }
        }

        // 将HEAD指向目标分支。
        File headFile = Utils.join(GITLET_DIR, "HEAD");
        Utils.writeContents(headFile, branchName);

        //清空暂存区
        saveStage(new Stage());

    }

    public static void branch(String branchName) {

        // 获取分支文件存放路径
        File branchFile = join(BRANCHES_DIR, branchName);
        // 检查同名分支是否存在
        if (branchFile.isFile()) {
            System.out.println("A branch with that name already exists.");
            return;
        }

        //获得当前 commit ID
        // 将当前commit ID 添加到分支文件。
        String currentCommitId = getCurrentCommitId();
        writeContents(branchFile, currentCommitId);

    }

    public static void rmBranch(String branchName) {
        // 1. 检查目标分支是否存在
        File targetBranch = join(BRANCHES_DIR, branchName);
        if (!targetBranch.isFile()) {
            System.out.println("A branch with that name does not exist.");
            return;
        }

        // 2. 检查目标分支是否为当前分支
        File currentBranch = join(BRANCHES_DIR, getCurrentBranch());
        if (currentBranch.equals(targetBranch)) {
            System.out.println("Cannot remove the current branch.");
            return;
        }

        // 3. 删除目标分支文件
        targetBranch.delete();
    }


    public static void reset(String commitId) {

        String fullCommitId = resolveCommitId(commitId);
        if (fullCommitId == null) {
            System.out.println("No commit with that id exists.");
            return;
        }

        Commit targetCommit = getCommitById(fullCommitId);
        Commit currentCommit = getCurrentCommit();

        HashMap<String, String> currentBlobs = currentCommit.getBlobs();

        HashMap<String, String> targetBlobs = targetCommit.getBlobs();

        if (hasUntrackedConflict(currentBlobs.keySet(), targetBlobs.keySet())) {
            System.out.println("There is an untracked file in the way; "
                + "delete it, or add and commit it first.");
            return;
        }

        for (String fileName : targetBlobs.keySet()) {
            restoreFile(targetCommit, fileName);
        }

        for (String fileName : currentBlobs.keySet()) {
            if (!targetBlobs.containsKey(fileName)) {
                File file = join(CWD, fileName);
                restrictedDelete(file);
            }
        }

        String currentBranch = getCurrentBranch();
        File branchFile = join(BRANCHES_DIR, currentBranch);
        writeContents(branchFile, fullCommitId);

        saveStage(new Stage());
    }


    private static void restoreFile(Commit commit, String fileName) {
        String blobId = commit.getBlobId(fileName);

        if (blobId == null) {
            System.out.println("File does not exist in that commit.");
            return;
        }

        // 1. 根据 blobId 找到 .gitlet/blobs 中的文件
        File blobFile = join(BLOBS_DIR, blobId);

        // 2. 读取 Blob 保存的原始文件内容
        byte[] content = readContents(blobFile);

        // 1. 找到工作目录中的目标文件
        File targetFile = join(CWD, fileName);

        // 2. 将刚才读取的 content 写入目标文件
        writeContents(targetFile, content);

    }


    private static String resolveCommitId(String prefix) {
        List<String> commitIds = plainFilenamesIn(COMMITS_DIR);

        String matchedId = null;

        for (String fullId : commitIds) {
            if (fullId.startsWith(prefix)) {
                // 如果 matchedId 还没有值，就记录 fullId
                if (matchedId == null) {
                    matchedId = fullId;
                } else {
                    // 发现第二个匹配项，说明前缀不唯一
                    return null;
                }
            }
        }

        return matchedId;
    }

    private static String getCurrentBranch() {
        /**读取HEAD指向的分支名称*/
        File currentBranch = join(GITLET_DIR, "HEAD");
        return readContentsAsString(currentBranch);
    }

    /**
     * 根据当前HEAD指向的分支，获取现在的commitId
     */
    private static String getCurrentCommitId() {
        String currentBranch = getCurrentBranch();
        File currentBranchPath = join(BRANCHES_DIR, currentBranch);
        String commitId = readContentsAsString(currentBranchPath);
        return commitId;
    }

    /**
     * 获取当前commit的具体内容
     */
    private static Commit getCurrentCommit() {
        String currentCommitId = getCurrentCommitId();
        File commitFile = join(COMMITS_DIR, currentCommitId);
        Commit commit = readObject(commitFile, Commit.class);
        return commit;
    }

    /**
     * 将存入磁盘的stage 文件恢复成 object
     */
    private static Stage loadStage() {
        return readObject(STAGE_FILE, Stage.class);
    }

    /**
     * 将当前的stage 存入 stage文件中
     */
    private static void saveStage(Stage stage) {
        // TODO
        writeObject(STAGE_FILE, stage);
    }


    /**
     * log 信息的统一输出格式
     */
    private static void printCommit(String commitId, Commit commit) {
        System.out.println("===");
        System.out.println("commit " + commitId);

        // 如果是 Merge Commit，输出两个父节点 ID 的前七位
        if (commit.getSecondParentId() != null) {
            System.out.println("Merge: "
                    + commit.getParentId().substring(0, 7)
                    + " "
                    + commit.getSecondParentId().substring(0, 7));
        }

        SimpleDateFormat formatter = new SimpleDateFormat(
                "EEE MMM d HH:mm:ss yyyy Z", Locale.US);

        System.out.println("Date: "
                + formatter.format(commit.getTimestamp()));

        System.out.println(commit.getMessage());
        System.out.println();
    }


    /**
     * 检查即将写入工作目录的文件是否会覆盖未追踪文件。
     *
     * @param trackedFiles 当前 Commit 追踪的文件名集合
     * @param filesToWrite 即将写入工作目录的文件名集合
     * @return 如果存在未追踪文件冲突则返回 true，否则返回 false
     */
    private static boolean hasUntrackedConflict(
            Set<String> trackedFiles,
            Set<String> filesToWrite
    ) {

        // 1. 遍历即将写入的文件
        for (String fileName : filesToWrite) {

            // 2. 获取对应的工作目录文件
            File targetFile = join(CWD, fileName);

            // 3. 判断是否存在未追踪文件冲突
            if (targetFile.isFile() && !trackedFiles.contains(fileName)) {

                // 4. 如果存在冲突，返回 true
                return true;
            }
        }

        // 5. 所有文件检查完毕后，返回 false
        return false;
    }


}
