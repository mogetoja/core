package pl.kranmc.core.modules.sety;

import java.lang.reflect.Method;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.plugin.RegisteredServiceProvider;

/** Most do Vault przez refleksje (bez twardej zaleznosci). */
final class Eco {

    private Class<?> api() {
        try {
            return Class.forName("net.milkbowl.vault.economy.Economy", true, Eco.class.getClassLoader());
        } catch (Throwable t) {
            return null;
        }
    }

    private Object provider(Class<?> cls) {
        RegisteredServiceProvider<?> reg = Bukkit.getServicesManager().getRegistration(cls);
        return reg == null ? null : reg.getProvider();
    }

    boolean available() {
        Class<?> cls = api();
        return cls != null && provider(cls) != null;
    }

    /** Pobiera pieniadze. Zwraca false, gdy gracza nie stac lub brak ekonomii. */
    boolean charge(OfflinePlayer p, double amount) {
        try {
            Class<?> cls = api();
            if (cls == null) {
                return false;
            }
            Object eco = provider(cls);
            if (eco == null) {
                return false;
            }
            Method has = cls.getMethod("has", OfflinePlayer.class, double.class);
            if (!((Boolean) has.invoke(eco, p, amount))) {
                return false;
            }
            Method withdraw = cls.getMethod("withdrawPlayer", OfflinePlayer.class, double.class);
            Object resp = withdraw.invoke(eco, p, amount);
            Method ok = resp.getClass().getMethod("transactionSuccess");
            return (Boolean) ok.invoke(resp);
        } catch (Throwable t) {
            return false;
        }
    }
}
