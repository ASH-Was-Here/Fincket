package com.fincket.app.viewmodel;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;
import com.fincket.app.util.ReportClient;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class ReportViewModel extends ViewModel {
  private final ExecutorService worker = Executors.newSingleThreadExecutor();
  private final MutableLiveData<ReportClient.Result> state =
      new MutableLiveData<>(ReportClient.Result.IDLE);
  private String lastMessage, requestId;

  public LiveData<ReportClient.Result> state() {
    return state;
  }

  public void send(String endpoint, String message) {
    if (state.getValue() == ReportClient.Result.SENDING) return;
    if (!message.equals(lastMessage)) {
      lastMessage = message;
      requestId = UUID.randomUUID().toString();
    }
    String id = requestId;
    state.setValue(ReportClient.Result.SENDING);
    worker.execute(() -> state.postValue(ReportClient.post(endpoint, message, id)));
  }

  public void clearAccepted() {
    lastMessage = null;
    requestId = null;
    state.setValue(ReportClient.Result.IDLE);
  }

  @Override
  protected void onCleared() {
    worker.shutdown();
  }
}
