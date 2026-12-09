package me.tokensmp;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.NamespacedKey;
import org.bukkit.command.CommandSender;
import org.bukkit.command.PluginCommand;
import org.bukkit.plugin.java.JavaPlugin;

public final class TokenSMP extends JavaPlugin {
    private static final MiniMessage MM = MiniMessage.miniMessage();

    private TokenService tokens;
    private AbilityService abilities;
    private RtpService rtp;
    private NamespacedKey safeKey;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        safeKey = new NamespacedKey(this, "safe_explosion");
        tokens = new TokenService(this);
        abilities = new AbilityService(this, tokens);
        rtp = new RtpService(this);

        getServer().getPluginManager().registerEvents(new TokenListener(this, tokens, abilities), this);
        getServer().getPluginManager().registerEvents(new TokenMenu.MenuListener(this, tokens), this);

        PluginCommand tokensCmd = getCommand("tokens");
        if (tokensCmd != null) {
            TokenCommand handler = new TokenCommand(this, tokens);
            tokensCmd.setExecutor(handler);
            tokensCmd.setTabCompleter(handler);
        }
        PluginCommand rtpCmd = getCommand("rtp");
        if (rtpCmd != null) rtpCmd.setExecutor(new RtpCommand(this, rtp));

        tokens.registerRecipes();
        abilities.startPassiveTask();
        getLogger().info("TokenSMP enabled.");
    }

    @Override
    public void onDisable() {
        if (tokens != null) tokens.unregisterRecipes();
    }

    public void reload() {
        reloadConfig();
        tokens.registerRecipes();
    }

    public NamespacedKey safeKey() { return safeKey; }
    public boolean particles() { return getConfig().getBoolean("effects.particles", true); }
    public boolean sounds() { return getConfig().getBoolean("effects.sounds", true); }

    /** A message from config.yml with {placeholders} filled in, no prefix. */
    public Component format(String key, String... pairs) {
        String raw = getConfig().getString("messages." + key, "<red>Missing message: " + key);
        for (int i = 0; i + 1 < pairs.length; i += 2) {
            raw = raw.replace("{" + pairs[i] + "}", pairs[i + 1]);
        }
        return MM.deserialize(raw);
    }

    public void message(CommandSender to, String key, String... pairs) {
        String prefix = getConfig().getString("messages.prefix", "");
        to.sendMessage(MM.deserialize(prefix).append(format(key, pairs)));
    }
}
