package com.plu.plugin.storage;

import javax.net.ssl.SSLSocket;
import javax.net.ssl.SSLSocketFactory;
import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.ByteArrayOutputStream;
import java.io.Closeable;
import java.io.EOFException;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * 极简 RESP 客户端：只实现本插件需要的命令（AUTH / SELECT / PING / HGET / HSET / HGETALL / HDEL / INCR），
 * 避免引入额外 Redis 客户端与日志依赖。命令串行执行并自动重连。
 */
final class RedisClient implements Closeable {

    static final class RedisException extends IOException {
        private static final long serialVersionUID = 1L;
        RedisException(String message) { super(message); }
    }

    private final String host;
    private final int port;
    private final int timeoutMs;
    private final boolean ssl;
    private Socket socket;
    private BufferedInputStream in;
    private BufferedOutputStream out;

    RedisClient(String host, int port, int timeoutMs, boolean ssl) throws IOException {
        this.host = host;
        this.port = port;
        this.timeoutMs = Math.max(500, timeoutMs);
        this.ssl = ssl;
        open();
    }

    private void open() throws IOException {
        Socket raw = new Socket();
        raw.connect(new InetSocketAddress(host, port), timeoutMs);
        raw.setSoTimeout(timeoutMs);
        raw.setTcpNoDelay(true);
        if (ssl) {
            SSLSocket sslSocket = (SSLSocket) ((SSLSocketFactory) SSLSocketFactory.getDefault())
                    .createSocket(raw, host, port, true);
            javax.net.ssl.SSLParameters params = sslSocket.getSSLParameters();
            params.setEndpointIdentificationAlgorithm("HTTPS");
            sslSocket.setSSLParameters(params);
            sslSocket.startHandshake();
            socket = sslSocket;
        } else {
            socket = raw;
        }
        in = new BufferedInputStream(socket.getInputStream());
        out = new BufferedOutputStream(socket.getOutputStream());
    }

    synchronized Object command(String... args) throws IOException {
        try {
            return execute(args);
        } catch (RedisException e) {
            throw e;
        } catch (IOException e) {
            // 连接断开时重连并重试一次
            closeQuietly();
            open();
            return execute(args);
        }
    }

    private Object execute(String... args) throws IOException {
        StringBuilder header = new StringBuilder();
        header.append('*').append(args.length).append("\r\n");
        out.write(header.toString().getBytes(StandardCharsets.UTF_8));
        for (String arg : args) {
            byte[] bytes = (arg == null ? "" : arg).getBytes(StandardCharsets.UTF_8);
            out.write(('$' + Integer.toString(bytes.length) + "\r\n").getBytes(StandardCharsets.UTF_8));
            out.write(bytes);
            out.write('\r');
            out.write('\n');
        }
        out.flush();
        return readReply();
    }

    private Object readReply() throws IOException {
        int type = in.read();
        if (type < 0) throw new EOFException("Redis connection closed");
        switch (type) {
            case '+':
                return readLine();
            case '-':
                throw new RedisException(readLine());
            case ':':
                return Long.parseLong(readLine());
            case '$': {
                int len = Integer.parseInt(readLine());
                if (len < 0) return null;
                byte[] data = readFully(len);
                expectCrlf();
                return new String(data, StandardCharsets.UTF_8);
            }
            case '*': {
                int count = Integer.parseInt(readLine());
                if (count < 0) return null;
                List<Object> list = new ArrayList<>(count);
                for (int i = 0; i < count; i++) list.add(readReply());
                return list;
            }
            default:
                throw new IOException("Unexpected RESP reply type: " + (char) type);
        }
    }

    private byte[] readFully(int len) throws IOException {
        byte[] data = new byte[len];
        int off = 0;
        while (off < len) {
            int n = in.read(data, off, len - off);
            if (n < 0) throw new EOFException("Redis connection closed");
            off += n;
        }
        return data;
    }

    private void expectCrlf() throws IOException {
        int cr = in.read();
        int lf = in.read();
        if (cr != '\r' || lf != '\n') throw new IOException("Malformed RESP frame");
    }

    private String readLine() throws IOException {
        ByteArrayOutputStream buf = new ByteArrayOutputStream();
        int prev = -1;
        int b;
        while ((b = in.read()) >= 0) {
            if (prev == '\r' && b == '\n') {
                byte[] arr = buf.toByteArray();
                return new String(arr, 0, arr.length - 1, StandardCharsets.UTF_8);
            }
            buf.write(b);
            prev = b;
        }
        throw new EOFException("Redis connection closed");
    }

    private void closeQuietly() {
        try { if (socket != null) socket.close(); } catch (IOException ignored) {}
        socket = null;
        in = null;
        out = null;
    }

    @Override
    public synchronized void close() {
        closeQuietly();
    }
}
