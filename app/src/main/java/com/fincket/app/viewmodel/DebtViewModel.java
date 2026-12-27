package com.fincket.app.viewmodel;

import android.app.Application;
import androidx.lifecycle.*;
import com.fincket.app.data.database.AppDatabase;
import com.fincket.app.data.entity.*;
import com.fincket.app.data.repository.DebtRepository;
import java.util.List;

public class DebtViewModel extends AndroidViewModel {
  public final DebtRepository repository;
  public final LiveData<List<Debt>> debts;
  public final LiveData<List<DebtPayment>> payments;

  public DebtViewModel(Application app) {
    super(app);
    repository = new DebtRepository(AppDatabase.getInstance(app));
    debts = repository.dao.debts();
    payments = repository.dao.payments();
  }
}
