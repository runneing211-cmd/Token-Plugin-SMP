package me.tokensmp;

import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

public final class RtpCommand implements CommandExecutor {
    private final TokenSMP plugin;
    private final RtpService rtp;

    public RtpCommand(TokenSMP plugin, RtpService rtp) {
        this.plugin = plugin;
        this.rtp = rtp;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player p)) {
            plugin.message(sender, "player-only");
            return true;
        }
        if (!p.hasPermission("tokensmp.rtp")) {
            plugin.message(p, "no-permission");
            return true;
        }
        rtp.start(p);
        return true;
    }
}
