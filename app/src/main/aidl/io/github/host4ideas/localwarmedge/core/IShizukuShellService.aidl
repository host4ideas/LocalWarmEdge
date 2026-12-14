package io.github.host4ideas.localwarmedge.core;

interface IShizukuShellService {
    void destroy() = 16777114;

    String runCommand(String command, String workDir, int timeoutSeconds) = 1;
}
