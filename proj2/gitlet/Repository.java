package gitlet;

import java.io.File;
import java.sql.Blob;
import java.util.*;
import java.text.SimpleDateFormat;

import static gitlet.Utils.*;

// TODO: any imports you need here

/** Represents a gitlet repository.
 *  TODO: It's a good idea to give a description here of what else this Class
 *  does at a high level.
 *
 *  @author wiilamsc
 */
public class Repository {
    /**
     * TODO: add instance variables here.
     *
     * List all instance variables of the Repository class here with a useful
     * comment above them describing what that variable represents and how that
     * variable is used. We've provided two examples for you.
     */

    /**
     * The current working directory.
     */
    public static final File CWD = new File(System.getProperty("user.dir"));
    /**
     * The .gitlet directory.
     */
    public static final File GITLET_DIR = join(CWD, ".gitlet");

    public static final File COMMITS_DIR = join(GITLET_DIR, "commits");

    public static final File BRANCHES_DIR = join(GITLET_DIR,"branches");

    public static final File BLOBS_DIR = join(GITLET_DIR,"blobs");

    public static final File STAGE_FILE = join(GITLET_DIR,"stage");

    /* TODO: fill in the rest of this class. */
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
        File masterFile = Utils.join(BRANCHES_DIR,"master");
        Utils.writeContents(masterFile,initialCommit.getId());

        // 创建 HEAD 并保存下来
        File headFile = Utils.join(GITLET_DIR,"HEAD");
        Utils.writeContents(headFile,"master");

        //创建 stage 并保存下来
        Stage stage = new Stage();
        writeObject(STAGE_FILE,stage);
    }

    private static void saveCommit(Commit commit) {
        // TODO
        String commitId = commit.getId();
        File commitFile = Utils.join(COMMITS_DIR, commitId);
        Utils.writeObject(commitFile,commit);
    }

    public static void add(String Filename) {
        /**
         1、检查目标文件是否存在*/
        File targetFile = join(CWD,Filename);
        if (!targetFile.isFile()){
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
        File blobFile = join(BLOBS_DIR,blobId);
        if (!blobFile.isFile()){
            writeContents(blobFile,content);
        }

        /**获取当前commit的blobId 和当前 add 的 blobId 做对比，如果两者相同则需要取消暂存，因为内容并没有发生改变，如果不同则需要把文件内容提交暂存区。*/
        Commit currentCommit = getCurrentCommit();
        String trackedBlobId = currentCommit.getBlobId(Filename);
        Stage stage = loadStage();
        if (blobId.equals(trackedBlobId)){
            stage.unStage(Filename);
        }else {
            stage.add(Filename,blobId);
        }
        stage.unStageRemoval(Filename);
        saveStage(stage);

    }

    /**commit 函数*/
    public static void commit(String message){

        // TODO: 检查 message 是否为空
        // 如果为空，输出错误信息并 return
        if (message.trim().isEmpty()){
            System.out.println("Please enter a commit message.");
            return;
        }

        Stage stage = loadStage();
        if (stage.isEmpty()){
            System.out.println("No changes added to the commit.");
            return;
        }

        /**获取父 commit 的blob*/
        Commit parentCommit = getCurrentCommit();
        HashMap<String,String> newBlobs = parentCommit.getBlobs();

        newBlobs.putAll(stage.getAdditions());

        for (String fileName : stage.getRemoval()) {
            // 根据 fileName 删除 newBlobs 中的映射
            newBlobs.remove(fileName);
        }

        /**保存 当前commit*/
        String parentId=parentCommit.getId();
        Commit newCommit = new Commit(message,parentId,newBlobs);
        saveCommit(newCommit);

        /**更新当前 branch 所指向的commit*/
        String currentBranch = getCurrentBranch();
        File branchFile = join(BRANCHES_DIR,currentBranch);

        String newCommitId =newCommit.getId();
        writeContents(branchFile,newCommitId);

        /**清除暂存区*/
        saveStage(new Stage());
    }

    /**rm 方法*/
    public static void rm(String fileName){

        /** 加载暂存区和当前 commit */
        Stage stage = loadStage();
        Commit currentCommit = getCurrentCommit();

        if (!stage.isStagedForAddition(fileName) && currentCommit.getBlobId(fileName)== null) {
            System.out.println("No reason to remove the file.");
            return;
        }

        /**取消被删除文件在暂存区的添加暂存*/
        if (stage.isStagedForAddition(fileName)){
            stage.unStage(fileName);
        }

        /**1、检查被删除文件是否被当前 commit 追踪
         * 2、标记文件在下一次 Commit 中不再被追踪
         * 3、并将该文件从当前工作目录下删除*/

        if (currentCommit.getBlobId(fileName)!= null){
            stage.stageRemoval(fileName);

            File targetFile = join(CWD,fileName);

            // 使用 restrictedDelete 删除 targetFile
            restrictedDelete(targetFile);
        }

        saveStage(stage);

    }


    public static void log() {
        Commit current = getCurrentCommit();

        while (current!= null) {

            // 输出commit 信息
           printCommit(current);

            String parentId = current.getParentId();

            if (parentId == null) {
                break;
            }

            current = getCommitById(parentId);
        }
    }

    public static void globalLog() {

        // 获取 commits 目录下所有 Commit 文件名
        List<String> commitFiles = plainFilenamesIn(COMMITS_DIR);

        // 遍历这些文件名
        for(String fileName : commitFiles){
            Commit commit = getCommitById(fileName);
            printCommit(commit);
        }
    }


    public static Commit getCommitById(String commitId) {
        // 1. 根据 commitId 找到对应的文件
        File commit = join(COMMITS_DIR,commitId);

        // 2. 使用 readObject() 读取 Commit
        Commit commitContent = readObject(commit,Commit.class);

        // 3. 返回 Commit 对象
        return commitContent;
    }


    public static void find(String message){
        List<String> commitFiles = plainFilenamesIn(COMMITS_DIR);

        boolean found = false;

        for (String commitId : commitFiles){
            Commit commit = getCommitById(commitId);

            if (commit.getMessage().equals(message)){
                System.out.println(commitId);
                found = true;
            }
        }

        if (!found){
            System.out.println("Found no commit with that message.");
        }
    }


    public static void status(){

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

        System.out.println("=== Staged Files ===");

        Stage stage = loadStage();
        HashMap<String, String> additions = stage.getAdditions();

        TreeSet<String> sortedFiles =
                new TreeSet<>(additions.keySet());

// TODO: 遍历 sortedFiles，逐行输出文件名
        for (String files: sortedFiles){
            System.out.println(files);
        }

        System.out.println();



        System.out.println("=== Removed Files ===");

// 1. 获取 stage 的 removal 集合
        HashSet<String> removal = stage.getRemoval();

// 2. 使用 TreeSet 按字典序排序
        TreeSet<String> removals = new TreeSet<>(removal);

// 3. 使用增强 for 循环输出文件名
        for (String removalName: removals){
            System.out.println(removalName);
        }

        System.out.println();

        System.out.println("=== Modifications Not Staged For Commit ===");
        System.out.println();
        System.out.println("=== Untracked Files ===");
        System.out.println();
    }


    // merge 方法

    public static void merge(String branchName){
        // 1.检查暂存区是否为空
        Stage stage = loadStage();

        if (!stage.getAdditions().isEmpty() || !stage.getRemoval().isEmpty()){
            System.out.println("You have uncommitted changes.");
            return;
        }
        //2. 检查目标分支是否存在
        File targetBranch = join(BRANCHES_DIR,branchName);
        if (!targetBranch.exists()){
            System.out.println("A branch with that name does not exist.");
            return;
        }
        //3. 检查目标分支是否合并自身分支
        String currentBranch = getCurrentBranch();

        if (currentBranch.equals(branchName)){
            System.out.println("Cannot merge a branch with itself.");
            return;
        }

        // 获取三方合并所需要的 commitId
        String currentCommitId = getCurrentCommitId();
        String targetCommitId =readContentsAsString(targetBranch);
        String splitCommitId = findSplitPoint(currentCommitId,targetCommitId);


        // 根据已有的三个commitId 获取对应的commit 对象
        Commit currentCommit = getCommitById(currentCommitId);
        Commit targetCommit = getCommitById(targetCommitId);
        Commit splitCommit = getCommitById(splitCommitId);

        // 5. 判断目标分支是否为当前分支的祖先
        if (targetCommitId.equals(splitCommitId)) {
            System.out.println("Given branch is an ancestor of the current branch.");
            return;
        }

        if (currentCommitId.equals(splitCommitId)) {
            // Fast-forward 处理逻辑

            // 1. 检查未追踪文件冲突
            if (hasUntrackedConflict(currentCommit.getBlobs().keySet(),targetCommit.getBlobs().keySet())){
                System.out.println("There is an untracked file in the way; delete it, or add and commit it first.");
                return;
            }

            // 2. 切换到目标分支
            checkoutBranch(branchName);

            // 3. 输出快进成功信息
            System.out.println("Current branch fast-forwarded.");

            // 4. 结束 merge
            return;
        }

        // 三方文件合并。
         HashMap<String,String> currentBlobs = currentCommit.getBlobs();
         HashMap<String,String> targetBlobs = targetCommit.getBlobs();
        HashMap<String,String> splitBlobs = splitCommit.getBlobs();

            //1、把三个 commit 中所有的文件集合合并到一个大集合中
        HashSet<String> allFiles = new HashSet<>();
        allFiles.addAll(currentBlobs.keySet());
        allFiles.addAll(targetBlobs.keySet());
        allFiles.addAll(splitBlobs.keySet());

        // 记录本次 merge 是否有冲突
        boolean hasConflict = false;

        for (String fileName : allFiles) {
            // 获取文件在三个 Commit 中的 Blob ID

            String splitBlobId = splitBlobs.get(fileName);
            String currentBlobId = currentBlobs.get(fileName);
            String targetBlobId = targetBlobs.get(fileName);



            // 当前分支是否改变了文件
            boolean currentChanged = !Objects.equals(currentBlobId,splitBlobId);

            // 目标分支是否改变了文件
            boolean targetChanged = !Objects.equals(targetBlobId,splitBlobId);

            // 两个分支的文件状态是否相同
            boolean sameResult = Objects.equals(currentBlobId,targetBlobId);

            if (!currentChanged && targetChanged) {
                // 采用 Target 的文件状态
                if (targetBlobId == null) {
                    // 删除文件，并暂存删除
                    rm(fileName);

                } else {
                    // 恢复目标版本，并暂存添加
                    restoreFile(targetCommit,fileName);
                    add(fileName);

                }
            }else if (currentChanged && targetChanged && !sameResult){
                writeConflictFile(currentBlobId, targetBlobId, fileName);
                hasConflict = true;
            }
        }


        if (hasConflict){
            System.out.println("Encountered a merge conflict.");
        }


    }

// merge 的工具方法
    /**
     * 生成包含两个分支内容及冲突标记的文件，
     * 将其写入工作目录并暂存。
     *
     * @param currentBlobId 当前分支的 Blob ID，可为 null
     * @param targetBlobId 目标分支的 Blob ID，可为 null
     * @param fileName 发生合并冲突的文件名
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
        File targetFile = join(CWD,fileName);
        writeContents(targetFile,conflictContent);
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
        if (blobId == null){
            return "";
        }
        File file = join(BLOBS_DIR,blobId);
        return readContentsAsString(file);
    }

// 寻找父节点
    private static HashSet<String> getAncestors(String commitId){
        HashSet<String> ancestors = new HashSet<>();
        collectAncestors(commitId,ancestors);
        return ancestors;
    }

    //辅助函数，具体寻找父节点。
    private static void collectAncestors(String commitId,HashSet<String> ancestors){
        // 1、递归的终止条件
        if(commitId == null || ancestors.contains(commitId)){
            return;
        }

        // 将当前的 commitId 加入 ancestors
        ancestors.add(commitId);

        // 获取当前的commit 对象
        Commit currentCommit = getCommitById(commitId);

        //递归访问第一父节点
        collectAncestors(currentCommit.getParentId(),ancestors);

        //递归访问第二父节点
        collectAncestors(currentCommit.getSecondParentId(),ancestors);
    }

    private static String findSplitPoint(String currentCommitId,String targetCommitId){
        HashSet<String> currentAncestors = getAncestors(currentCommitId);
        HashSet<String> targetAncestors = getAncestors(targetCommitId);

        HashSet<String> commonAncestors = new HashSet<>();

        // TODO: 找出所有共同祖先
        for(String commit : currentAncestors){
            if (targetAncestors.contains(commit)){
                commonAncestors.add(commit);
            }
        }
        // TODO: 从共同祖先中筛选出分叉点
        HashSet<String> candidates = new HashSet<>(commonAncestors);

        for (String commitId:commonAncestors){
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
        restoreFile(commit,fileName);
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
        restoreFile(commit,fileName);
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

        if (hasUntrackedConflict(currentBlobs.keySet(),targetBlobs.keySet())) {
            System.out.println("There is an untracked file in the way; delete it, or add and commit it first.");
            return;
        }

        // 恢复目标commit的代码到当前工作目录
        for (String fileName : targetBlobs.keySet()) {
            restoreFile(targetCommit, fileName);
        }

        for (String fileName : currentBlobs.keySet()) {
            // TODO: 判断目标 Commit 是否追踪该文件

            // TODO: 如果没有追踪，则从工作目录删除该文件
            if (!targetBlobs.containsKey(fileName)){
                File file = join(CWD,fileName);
                restrictedDelete(file);
            }
        }

        // 将HEAD指向目标分支。
        File headFile = Utils.join(GITLET_DIR, "HEAD");
        Utils.writeContents(headFile, branchName);

        //清空暂存区
        saveStage(new Stage());

    }

    public static void branch(String branchName){

        // 获取分支文件存放路径
        File branchFile = join(BRANCHES_DIR,branchName);
        // 检查同名分支是否存在
        if(branchFile.isFile()){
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
        File targetBranch = join(BRANCHES_DIR,branchName);
        if (!targetBranch.isFile()){
            System.out.println("A branch with that name does not exist.");
            return;
        }

        // 2. 检查目标分支是否为当前分支
        File currentBranch = join(BRANCHES_DIR,getCurrentBranch());
        if (currentBranch.equals(targetBranch)){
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
            System.out.println("There is an untracked file in the way; delete it, or add and commit it first.");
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
        File blobFile = join(BLOBS_DIR,blobId);

        // 2. 读取 Blob 保存的原始文件内容
        byte[] content = readContents(blobFile);

        // 1. 找到工作目录中的目标文件
        File targetFile = join(CWD,fileName);

        // 2. 将刚才读取的 content 写入目标文件
        writeContents(targetFile,content);

    }


    private static String resolveCommitId(String prefix) {
        List<String> commitIds = plainFilenamesIn(COMMITS_DIR);

        String matchedId = null;

        for (String fullId : commitIds) {
            if (fullId.startsWith(prefix)) {
                // 如果 matchedId 还没有值，就记录 fullId
                if (matchedId == null){
                    matchedId = fullId;
                }else {
                    // 发现第二个匹配项，说明前缀不唯一
                    return null;
                }
            }
        }

        return matchedId;
    }

    private static String getCurrentBranch(){
        /**读取HEAD指向的分支名称*/
       File currentBranch = join(GITLET_DIR,"HEAD");
       return readContentsAsString(currentBranch);
    }

    /**根据当前HEAD指向的分支，获取现在的commitId*/
    private static String getCurrentCommitId(){
      String currentBranch = getCurrentBranch();
      File currentBranchPath = join(BRANCHES_DIR,currentBranch);
      String commitId = readContentsAsString(currentBranchPath);
      return commitId;
    }

    /** 获取当前commit的具体内容 */
    private static Commit getCurrentCommit(){
        String currentCommitId = getCurrentCommitId();
        File commitFile = join(COMMITS_DIR,currentCommitId);
        Commit commit = readObject(commitFile,Commit.class);
        return commit;
    }

    /**将存入磁盘的stage 文件恢复成 object*/
    private static Stage loadStage(){
        return readObject(STAGE_FILE,Stage.class);
    }

    /** 将当前的stage 存入 stage文件中*/
    private static void saveStage(Stage stage) {
        // TODO
        writeObject(STAGE_FILE,stage);
    }


    /**log 信息的统一输出格式*/
    private static void printCommit(Commit commit) {
        // 将之前 log() 中的 Commit 输出代码移动到这里
        System.out.println("===");
        System.out.println("commit "+ commit.getId());

        // 在这里创建 SimpleDateFormat，并输出 Date: ...
        SimpleDateFormat formatter = new SimpleDateFormat("EEE MMM d HH:mm:ss yyyy Z",Locale.US);
        System.out.println("Date: "+ formatter.format(commit.getTimestamp()));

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
        for (String fileName:filesToWrite){

            // 2. 获取对应的工作目录文件
            File targetFile = join(CWD,fileName);

            // 3. 判断是否存在未追踪文件冲突
            if (targetFile.isFile() && !trackedFiles.contains(fileName)){

                // 4. 如果存在冲突，返回 true
                return true;
            }
        }

        // 5. 所有文件检查完毕后，返回 false
        return false;
    }


}