package com.ejemplo.separadorchat;

import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.World;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.AsyncPlayerChatEvent;
import org.bukkit.event.player.PlayerAdvancementDoneEvent;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.Arrays;

public class SeparadorChat extends JavaPlugin implements Listener {

    @Override
    public void onEnable() {
        saveDefaultConfig();
        getServer().getPluginManager().registerEvents(this, this);
        actualizarVisibilidadYTablist();
        getLogger().info("SeparadorChat activado: Chat, Jugadores y Tablist separados por mundo.");
    }

    private String obtenerGrupoMundo(World world) {
        String nombre = world.getName();
        FileConfiguration config = getConfig();

        if (config.contains("juntados." + nombre)) {
            return config.getString("juntados." + nombre);
        }

        return nombre.replace("_nether", "")
                     .replace("_the_end", "")
                     .replace("_end", "");
    }

    private void actualizarVisibilidadYTablist() {
        for (Player p1 : Bukkit.getOnlinePlayers()) {
            String grupo1 = obtenerGrupoMundo(p1.getWorld());
            for (Player p2 : Bukkit.getOnlinePlayers()) {
                if (p1.equals(p2)) continue;
                String grupo2 = obtenerGrupoMundo(p2.getWorld());
                if (grupo1.equals(grupo2)) {
                    p1.showPlayer(this, p2);
                } else {
                    p1.hidePlayer(this, p2);
                }
            }
        }
    }

    @EventHandler
    public void alEntrar(PlayerJoinEvent event) {
        Player jugador = event.getPlayer();
        String grupo = obtenerGrupoMundo(jugador.getWorld());
        String mensajeEntrada = event.getJoinMessage();

        event.setJoinMessage(null);
        if (mensajeEntrada != null && !mensajeEntrada.isEmpty()) {
            for (Player online : Bukkit.getOnlinePlayers()) {
                if (obtenerGrupoMundo(online.getWorld()).equals(grupo)) {
                    online.sendMessage(mensajeEntrada);
                }
            }
        }

        Bukkit.getScheduler().runTaskLater(this, this::actualizarVisibilidadYTablist, 1L);
    }

    @EventHandler
    public void alSalir(PlayerQuitEvent event) {
        Player jugador = event.getPlayer();
        String grupo = obtenerGrupoMundo(jugador.getWorld());
        String mensajeSalida = event.getQuitMessage();

        event.setQuitMessage(null);
        if (mensajeSalida != null && !mensajeSalida.isEmpty()) {
            for (Player online : Bukkit.getOnlinePlayers()) {
                if (!online.equals(jugador) && obtenerGrupoMundo(online.getWorld()).equals(grupo)) {
                    online.sendMessage(mensajeSalida);
                }
            }
        }
    }

    @EventHandler
    public void alCambiarMundo(PlayerChangedWorldEvent event) {
        actualizarVisibilidadYTablist();
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void alChatear(AsyncPlayerChatEvent event) {
        String grupoEmisor = obtenerGrupoMundo(event.getPlayer().getWorld());
        event.getRecipients().removeIf(receptor ->
                !obtenerGrupoMundo(receptor.getWorld()).equals(grupoEmisor)
        );
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void alMorir(PlayerDeathEvent event) {
        Player muerto = event.getEntity();
        String grupo = obtenerGrupoMundo(muerto.getWorld());
        FileConfiguration config = getConfig();

        String rutaMuertes = "stats." + grupo + "." + muerto.getUniqueId() + ".muertes";
        config.set(rutaMuertes, config.getInt(rutaMuertes, 0) + 1);

        Player asesino = muerto.getKiller();
        if (asesino != null && !asesino.equals(muerto)) {
            String rutaKills = "stats." + grupo + "." + asesino.getUniqueId() + ".kills";
            config.set(rutaKills, config.getInt(rutaKills, 0) + 1);
        }
        saveConfig();

        String mensajeMuerte = event.getDeathMessage();
        event.setDeathMessage(null);
        if (mensajeMuerte != null && !mensajeMuerte.isEmpty()) {
            for (Player online : Bukkit.getOnlinePlayers()) {
                if (obtenerGrupoMundo(online.getWorld()).equals(grupo)) {
                    online.sendMessage(mensajeMuerte);
                }
            }
        }
    }

    @EventHandler
    public void alLogro(PlayerAdvancementDoneEvent event) {
        if (event.message() == null) return;
        String grupo = obtenerGrupoMundo(event.getPlayer().getWorld());
        var mensaje = event.message();
        event.message(null);

        for (Player online : Bukkit.getOnlinePlayers()) {
            if (obtenerGrupoMundo(online.getWorld()).equals(grupo)) {
                online.sendMessage(mensaje);
            }
        }
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        String cmd = command.getName().toLowerCase();

        if (cmd.equals("jtchat")) {
            if (!sender.hasPermission("separadorchat.admin")) {
                sender.sendMessage(ChatColor.RED + "No tienes permiso para usar este comando.");
                return true;
            }
            if (args.length != 2) {
                sender.sendMessage(ChatColor.RED + "Uso: /jtchat <mundo_origen> <mundo_destino>");
                return true;
            }
            String origen = Arrays.asList(args).get(0);
            String destino = Arrays.asList(args).get(1);

            getConfig().set("juntados." + origen, destino);
            saveConfig();
            actualizarVisibilidadYTablist();
            sender.sendMessage(ChatColor.GREEN + "¡Listo! " + ChatColor.YELLOW + origen + ChatColor.GREEN + " ahora comparte chat, tablist, jugadores y muertes con " + ChatColor.YELLOW + destino + ChatColor.GREEN + ".");
            return true;
        }

        if (cmd.equals("stats")) {
            if (!(sender instanceof Player player)) {
                sender.sendMessage("Solo los jugadores pueden usar este comando.");
                return true;
            }
            String grupo = obtenerGrupoMundo(player.getWorld());
            int kills = getConfig().getInt("stats." + grupo + "." + player.getUniqueId() + ".kills", 0);
            int muertes = getConfig().getInt("stats." + grupo + "." + player.getUniqueId() + ".muertes", 0);

            player.sendMessage(ChatColor.GOLD + "=== Tus Stats en " + ChatColor.AQUA + grupo + ChatColor.GOLD + " ===");
            player.sendMessage(ChatColor.GREEN + "Kills: " + ChatColor.WHITE + kills);
            player.sendMessage(ChatColor.RED + "Muertes: " + ChatColor.WHITE + muertes);
            return true;
        }

        return false;
    }
}
