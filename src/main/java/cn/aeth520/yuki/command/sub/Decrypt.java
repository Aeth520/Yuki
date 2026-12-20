package cn.aeth520.yuki.command.sub;

import cn.aeth520.yuki.PluginLoader;
import cn.aeth520.yuki.command.AbstractCommand;
import cn.aeth520.yuki.util.encrypt.AesCipher;

import org.bukkit.command.CommandSender;
import org.jetbrains.annotations.NotNull;

public final class Decrypt extends AbstractCommand {
    public Decrypt() {
        super(
                "Decrypt code",
                "yuki.commands.decrypt",
                false
        );
    }

    @Override
    public void execute(@NotNull CommandSender sender, @NotNull String label, @NotNull String[] args) {
        if (args.length < 1) {
            sender.sendMessage(PluginLoader.INSTANCE.getTranslations().i18n("commands.decrypt.usage"));
            return;
        }

        String cipherText = String.join(" ", args).trim();

        try {
            String decrypted = AesCipher.decrypt(cipherText);
            sender.sendMessage(PluginLoader.INSTANCE.getTranslations().i18n("commands.decrypt.message")
                    .replace("%message%", decrypted));
        } catch (Exception e) {
            sender.sendMessage(PluginLoader.INSTANCE.getTranslations().i18n("commands.decrypt.fail")
                    .replace("%message%", e.getMessage() == null ? "unknown" : e.getMessage()));
        }
    }
}
