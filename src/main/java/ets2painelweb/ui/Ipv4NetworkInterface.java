package ets2painelweb.ui;

import static ets2painelweb.Language.tr;

import ets2painelweb.keys.LocalNetworkAddresses;

import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.net.SocketException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

public record Ipv4NetworkInterface(String id, String name, String ip) {

    boolean localOnly() { return ip.startsWith("127."); }

    @Override
    public String toString() {
        return (id.equals("lo") ? tr("Только этот компьютер", "This PC only") : name) + "  (" + ip + ")";
    }

    public static List<Ipv4NetworkInterface> listActiveLocalNetworkFirst() {
        List<Ipv4NetworkInterface> interfaces = new ArrayList<>();
        try {
            for (NetworkInterface network : Collections.list(NetworkInterface.getNetworkInterfaces())) {
                if (!network.isUp() || network.isLoopback()) continue;
                for (InetAddress address : Collections.list(network.getInetAddresses())) {
                    if (address instanceof Inet4Address && !address.isLinkLocalAddress()) {
                        interfaces.add(new Ipv4NetworkInterface(network.getName(), network.getDisplayName(),
                                address.getHostAddress()));
                        break;
                    }
                }
            }
        } catch (SocketException ignored) {
        }
        interfaces.sort(Comparator.comparing(network -> !LocalNetworkAddresses.isLocalNetwork(network.ip())));
        if (interfaces.isEmpty()) interfaces.add(new Ipv4NetworkInterface("lo", tr("Только этот компьютер", "This PC only"), "127.0.0.1"));
        return interfaces;
    }
}
