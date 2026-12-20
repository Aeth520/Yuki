package cn.aeth520.yuki.util.client;

public interface LatencyTransactions {
    void addRealTimeTask(int transaction, Runnable runnable);

    void addRealTimeTaskAsync(int transaction, Runnable runnable);

    void handleNettySyncTransaction(int receivedTransactionId);
}
