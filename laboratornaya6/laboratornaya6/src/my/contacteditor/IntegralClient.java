package my.contacteditor;

import java.io.*;
import java.net.Socket;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class IntegralClient {
    private static final int NUM_THREADS = 6;
    private Socket socket;
    private ObjectOutputStream out;
    private ObjectInputStream in;
    private ExecutorService threadPool;

    public IntegralClient(String host, int port) throws IOException {
        socket = new Socket(host, port);
        out = new ObjectOutputStream(socket.getOutputStream());
        in = new ObjectInputStream(socket.getInputStream());
        threadPool = Executors.newFixedThreadPool(NUM_THREADS);
        System.out.println("Клиент подключился к " + host + ":" + port);
    }

    public void start() {
        try {
            Message readyMsg = new Message(Message.Type.READY);
            out.writeObject(readyMsg);
            out.flush();
            System.out.println("Клиент готов, ожидание задач...");

            while (true) {
                Message msg = (Message) in.readObject();
                if (msg.getType() == Message.Type.TASK) {
                    final Message taskMsg = msg;
                    final long startTime = System.currentTimeMillis();
                    
                    System.out.println("\n ПОЛУЧЕНА ЗАДАЧА");
                    System.out.println("Задача " + taskMsg.getTaskId() + ": интервал [" + 
                                     taskMsg.getStart() + "; " + taskMsg.getEnd() + "], шаг " + taskMsg.getStep());
                    
                    threadPool.submit(() -> {
                        double res = calculate(taskMsg.getStart(), taskMsg.getEnd(), taskMsg.getStep());
                        long execTime = System.currentTimeMillis() - startTime;
                        
                        Message resultMsg = new Message(Message.Type.PARTIAL_RESULT);
                        resultMsg.setTaskId(taskMsg.getTaskId());
                        resultMsg.setResult(res);
                        resultMsg.setStart(taskMsg.getStart());
                        resultMsg.setEnd(taskMsg.getEnd());
                        
                        try {
                            synchronized (out) {
                                out.writeObject(resultMsg);
                                out.flush();
                            }
                            System.out.println("Результат: " + res + " (время: " + execTime + " мс)");
                        } catch (IOException e) {
                            e.printStackTrace();
                        }
                    });
                } else if (msg.getType() == Message.Type.SHUTDOWN) {
                    System.out.println("Клиент завершает работу");
                    break;
                }
            }
        } catch (Exception e) {
            System.err.println("Ошибка клиента: " + e.getMessage());
        } finally {
            stop();
        }
    }

    private double calculate(double start, double end, double step) {
        double sum = 0;
        double current = start;
        while (current < end) {
            double h = Math.min(step, end - current);
            sum += h * (Math.sqrt(current) + Math.sqrt(current + h)) / 2;
            current += h;
        }
        return sum;
    }

    public void stop() {
        try {
            threadPool.shutdown();
            if (in != null) in.close();
            if (out != null) out.close();
            if (socket != null) socket.close();
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    public static void main(String[] args) {
        String host = "localhost";
        int port = 12345;
        if (args.length >= 2) {
            host = args[0];
            port = Integer.parseInt(args[1]);
        }
        try {
            new IntegralClient(host, port).start();
        } catch (IOException e) {
            System.err.println("Ошибка подключения: " + e.getMessage());
        }
    }
}