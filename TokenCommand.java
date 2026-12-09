package me.tokensmp;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;

public final class TokenCommand implements TabExecutor {
    private static final MiniMessage MM = MiniMessage.miniMessage();
    private static final List<String> ADMIN_SUBS = List.of("give", "remove", "set", "reset", "reload");

    private final TokenSMP plugin;
    private final TokenService tokens;

    public TokenCommand(TokenSMP plugin, TokenService tokens) {
        this.plugin = plugin;
        this.tokens = tokens;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length == 0) {
            if (sender instanceof Player p) new TokenMenu(plugin, tokens, p).open(p);
            else plugin.message(sender, "player-only");
            return true;
        }
        String sub = args[0].toLowerCase(Locale.ROOT);
        switch (sub) {
            case "help" -> help(sender);
            case "list" -> list(sender);
            case "info" -> info(sender);
            case "cooldown" -> cooldown(sender, args);
            case "give", "remove", "set", "reset", "reload" -> {
                if (!sender.hasPermission("tokensmp.admin")) {
                    plugin.message(sender, "no-permission");
                    return true;
                }
                admin(sender, sub, args);
            }
            default -> help(sender);
        }
        return true;
    }

    // ---------- player commands ----------

    private void help(CommandSender s) {
        s.sendMessage(MM.deserialize("<gold><bold>TokenSMP commands"));
        s.sendMessage(MM.deserialize("<yellow>/tokens <gray>- Open the token menu"));
        s.sendMessage(MM.deserialize("<yellow>/token info <gray>- Show the token in your hand"));
        s.sendMessage(MM.deserialize("<yellow>/token list <gray>- List all tokens"));
        s.sendMessage(MM.deserialize("<yellow>/token cooldown <gray>- Check your cooldowns"));
        s.sendMessage(MM.deserialize("<yellow>/rtp <gray>- Teleport to a random location"));
        if (s.hasPermission("tokensmp.admin")) {
            s.sendMessage(MM.deserialize("<red>/tokens give <player> <token> [amount]"));
            s.sendMessage(MM.deserialize("<red>/tokens remove <player> <token>"));
            s.sendMessage(MM.deserialize("<red>/tokens set <player> <token>"));
            s.sendMessage(MM.deserialize("<red>/tokens reset <player>"));
            s.sendMessage(MM.deserialize("<red>/tokens cooldown <player> <token> reset"));
            s.sendMessage(MM.deserialize("<red>/tokens reload"));
        }
    }

    private void list(CommandSender s) {
        s.sendMessage(MM.deserialize("<gold><bold>All tokens"));
        for (TokenType t : TokenType.values()) {
            if (!tokens.enabled(t)) continue;
            s.sendMessage(MM.deserialize(tokens.coloredName(t) + " <gray>- " + tokens.active(t)));
        }
    }

    private void info(CommandSender s) {
        if (!(s instanceof Player p)) {
            plugin.message(s, "player-only");
            return;
        }
        TokenType t = tokens.tokenOf(p.getInventory().getItemInMainHand());
        if (t == null) {
            EnumSet<TokenType> set = tokens.carried(p);
            if (set.isEmpty()) {
                p.sendMessage(MM.deserialize("<gray>You are not carrying any tokens."));
                return;
            }
            p.sendMessage(MM.deserialize("<gold>Tokens you carry:"));
            for (TokenType c : set) {
                if (!c.isAdmin()) p.sendMessage(MM.deserialize(tokens.coloredName(c)));
            }
            return;
        }
        p.sendMessage(MM.deserialize(tokens.coloredName(t) + " Token <gray>(" + tokens.rarity(t).toLowerCase(Locale.ROOT) + ")"));
        p.sendMessage(MM.deserialize("<green>Passive: <white>" + tokens.passive(t)));
        p.sendMessage(MM.deserialize("<yellow>Active: <white>" + tokens.active(t)));
        if (!t.isAdmin()) p.sendMessage(MM.deserialize("<gray>Cooldown: " + tokens.cooldownSeconds(t) + "s"));
    }

    private void cooldown(CommandSender s, String[] args) {
        if (args.length >= 4 && args[3].equalsIgnoreCase("reset")) {
            if (!s.hasPermission("tokensmp.admin")) {
                plugin.message(s, "no-permission");
                return;
            }
            Player target = Bukkit.getPlayerExact(args[1]);
            TokenType t = TokenType.parse(args[2]);
            if (target == null) {
                plugin.message(s, "player-not-found");
            } else if (t == null) {
                plugin.message(s, "unknown-token");
            } else {
                tokens.resetCooldown(target.getUniqueId(), t);
                plugin.message(s, "cooldown-reset", "token", tokens.name(t), "player", target.getName());
            }
            return;
        }
        if (!(s instanceof Player p)) {
            plugin.message(s, "player-only");
            return;
        }
        boolean any = false;
        for (TokenType t : tokens.carried(p)) {
            if (t.isAdmin()) continue;
            any = true;
            long left = tokens.remainingMs(p.getUniqueId(), t);
            String state = left > 0 ? "<red>" + (left / 1000 + 1) + "s" : "<green>ready";
            p.sendMessage(MM.deserialize(tokens.coloredName(t) + "<gray>: " + state));
        }
        if (!any) p.sendMessage(MM.deserialize("<gray>You are not carrying any tokens."));
    }

    // ---------- admin commands ----------

    private void admin(CommandSender s, String sub, String[] args) {
        if (sub.equals("reload")) {
            plugin.reload();
            plugin.message(s, "reloaded");
            return;
        }
        if (args.length < 2) {
            help(s);
            return;
        }
        Player target = Bukkit.getPlayerExact(args[1]);
        if (target == null) {
            plugin.message(s, "player-not-found");
            return;
        }
        if (sub.equals("reset")) {
            tokens.remove(target, null);
            tokens.resetAllCooldowns(target.getUniqueId());
            plugin.message(s, "reset", "player", target.getName());
            return;
        }
        if (args.length < 3) {
            help(s);
            return;
        }
        TokenType t = TokenType.parse(args[2]);
        if (t == null) {
            plugin.message(s, "unknown-token");
            return;
        }
        switch (sub) {
            case "give" -> {
                int amount = 1;
                if (args.length >= 4) {
                    try {
                        amount = Math.max(1, Math.min(64, Integer.parseInt(args[3])));
                    } catch (NumberFormatException e) {
                        amount = 1;
                    }
                }
                tokens.give(target, t, amount);
                plugin.message(s, "given", "amount", String.valueOf(amount),
                        "token", tokens.name(t), "player", target.getName());
            }
            case "remove" -> {
                int count = tokens.remove(target, t);
                plugin.message(s, "removed", "count", String.valueOf(count),
                        "token", tokens.name(t), "player", target.getName());
            }
            case "set" -> {
                tokens.remove(target, null);
                tokens.give(target, t, 1);
                plugin.message(s, "set", "player", target.getName(), "token", tokens.name(t));
            }
            default -> help(s);
        }
    }

    // ---------- tab completion ----------

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        boolean admin = sender.hasPermission("tokensmp.admin");
        List<String> out = new ArrayList<>();
        if (args.length == 1) {
            out.addAll(List.of("help", "list", "info", "cooldown"));
            if (admin) out.addAll(ADMIN_SUBS);
        } else if (admin && args.length == 2 && !args[0].equalsIgnoreCase("reload")) {
            Bukkit.getOnlinePlayers().forEach(p -> out.add(p.getName()));
        } else if (admin && args.length == 3 && !args[0].equalsIgnoreCase("reset")) {
            for (TokenType t : TokenType.values()) out.add(t.name().toLowerCase(Locale.ROOT));
        } else if (admin && args.length == 4) {
            if (args[0].equalsIgnoreCase("cooldown")) out.add("reset");
            if (args[0].equalsIgnoreCase("give")) out.addAll(List.of("1", "5", "10"));
        }
        String last = args[args.length - 1].toLowerCase(Locale.ROOT);
        out.removeIf(x -> !x.toLowerCase(Locale.ROOT).startsWith(last));
        return out;
    }
}
