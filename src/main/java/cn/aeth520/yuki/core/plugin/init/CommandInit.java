package cn.aeth520.yuki.core.plugin.init;

import cn.aeth520.yuki.Yuki;
import cn.aeth520.yuki.command.MainCommand;
import cn.aeth520.yuki.core.plugin.interfaces.Init;
import cn.aeth520.yuki.util.message.LogUtils;

import static cn.aeth520.yuki.util.command.CommandBuilder.registerCommand;

public final class CommandInit implements Init {

    @Override
    public void init() {
        
        registerCommand(Yuki.getInstance(), new MainCommand(), "主命令", "yuki", "gr");

        LogUtils.consolePrefixed("&aCommands Initialized!");
    }
}