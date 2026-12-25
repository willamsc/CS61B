package gitlet;

/**
 * Driver class for Gitlet, a subset of the Git version-control system.
 *
 * @author willamsc
 */
public class Main {

    /**
     * Usage: java gitlet.Main ARGS, where ARGS contains
     * <COMMAND> <OPERAND1> <OPERAND2> ...
     */
    public static void main(String[] args) {
        //  what if args is empty?
        if (args.length == 0) {
            System.out.println("Please enter a command.");
            return;
        }
        String firstArg = args[0];


        switch (firstArg) {
            case "init":
                //  handle the `init` command
                Repository.init();
                break;
            case "add":
                //  handle the `add [filename]` command
                if (!Repository.GITLET_DIR.exists()) {
                    System.out.println(
                            "Not in an initialized Gitlet directory."
                    );
                    return;
                }


                if (args.length != 2) {
                    System.out.println("Incorrect operands.");
                    return;
                }
                Repository.add(args[1]);
                break;
            //  FILL THE REST IN
            case "commit":
                // 检查仓库是否初始化
                if (!Repository.GITLET_DIR.exists()) {
                    System.out.println(
                            "Not in an initialized Gitlet directory."
                    );
                    return;
                }

                // 检查是否缺少提交信息
                if (args.length == 1) {
                    System.out.println("Please enter a commit message.");
                    return;
                }

                // 检查参数是否过多
                if (args.length > 2) {
                    System.out.println("Incorrect operands.");
                    return;
                }

                // 调用 Repository.commit()
                Repository.commit(args[1]);

                break;

            case "rm":
                // 检查仓库初始化状态
                if (!Repository.GITLET_DIR.exists()) {
                    System.out.println(
                            "Not in an initialized Gitlet directory."
                    );
                    return;
                }

                // 检查参数数量
                if (args.length != 2) {
                    System.out.println("Incorrect operands.");
                    return;
                }

                // 调用 Repository.rm()
                Repository.rm(args[1]);

                break;

            case "log":
                // 1. 检查仓库是否初始化
                if (!Repository.GITLET_DIR.exists()) {
                    System.out.println(
                            "Not in an initialized Gitlet directory."
                    );
                    return;
                }

                // 2. 检查 args.length 是否等于 1
                // 参数错误输出 "Incorrect operands."
                if (args.length != 1) {
                    System.out.println("Incorrect operands.");
                    return;
                }

                // 3. 调用 Repository.log()
                Repository.log();
                break;
            case "global-log":
                // 1. 检查仓库是否初始化

                if (!Repository.GITLET_DIR.exists()) {
                    System.out.println(
                            "Not in an initialized Gitlet directory."
                    );
                    return;
                }
                // 2. 检查参数数量是否为 1
                if (args.length != 1) {
                    System.out.println("Incorrect operands.");
                    return;
                }
                Repository.globalLog();
                break;
            case "find":
                // 1. 检查仓库是否初始化
                if (!Repository.GITLET_DIR.exists()) {
                    System.out.println(
                            "Not in an initialized Gitlet directory."
                    );
                    return;
                }

                // 2. 检查参数数量是否为 2
                if (args.length != 2) {
                    System.out.println("Incorrect operands.");
                    return;
                }
                // 3. 调用 Repository.find()
                Repository.find(args[1]);
                break;

            case "status":
                // 1. 检查仓库是否初始化
                if (!Repository.GITLET_DIR.exists()) {
                    System.out.println(
                            "Not in an initialized Gitlet directory."
                    );
                    return;
                }
                // 2. 检查参数数量是否等于 1
                if (args.length != 1) {
                    System.out.println("Incorrect operands.");
                    return;
                }

                // 3. 调用 Repository.status()
                Repository.status();

                break;

            case "checkout":
                // 仓库初始化检查先参照其他命令

                if (args.length == 3 && args[1].equals("--")) {
                    Repository.checkoutFile(args[2]);
                } else if (args.length == 2) {
                    Repository.checkoutBranch(args[1]);
                } else if (args.length == 4 && args[2].equals("--")) {
                    Repository.checkoutFileFromCommit(args[1], args[3]);
                } else {
                    System.out.println("Incorrect operands.");
                }

                break;

            case "branch":
                if (args.length != 2) {
                    System.out.println("Incorrect operands.");
                    return;
                }

                Repository.branch(args[1]);
                break;

            case "rm-branch":
                if (args.length != 2) {
                    System.out.println("Incorrect operands.");
                    return;
                }

                Repository.rmBranch(args[1]);
                break;
            case "reset":
                if (args.length != 2) {
                    System.out.println("Incorrect operands.");
                    return;
                }
                Repository.reset(args[1]);
                break;
            case "merge":
                if (args.length != 2) {
                    System.out.println("Incorrect operands.");
                    return;
                }

                Repository.merge(args[1]);
                break;
            case "add-remote":
                if (args.length != 3) {
                    System.out.println("Incorrect operands.");
                    return;
                }
                Remotes.add(args[1], args[2]);
                break;
            case "rm-remote":
                if (args.length != 2) {
                    System.out.println("Incorrect operands.");
                    return;
                }
                Remotes.remove(args[1]);
                break;
            case "push":
                if (args.length != 3) {
                    System.out.println("Incorrect operands.");
                    return;
                }
                Remotes.push(args[1], args[2]);
                break;
            case "fetch":
                if (args.length != 3) {
                    System.out.println("Incorrect operands.");
                    return;
                }
                Remotes.fetch(args[1], args[2]);
                break;
            case "pull":
                if (args.length != 3) {
                    System.out.println("Incorrect operands.");
                    return;
                }
                Remotes.pull(args[1], args[2]);
                break;

            default:
                System.out.println(
                        "No command with that name exists."
                );
                break;
        }
    }
}
