package com.fincket.app.viewmodel;

import android.app.Application;
import androidx.lifecycle.*;
import com.fincket.app.data.database.AppDatabase;
import com.fincket.app.data.entity.*;
import com.fincket.app.data.repository.FinancialGoalRepository;
import java.util.List;

public class FinancialGoalViewModel extends AndroidViewModel {
  public final FinancialGoalRepository repository;
  public final LiveData<List<FinancialGoal>> goals;
  public final LiveData<List<GoalContribution>> contributions;

  public FinancialGoalViewModel(Application app) {
    super(app);
    repository = new FinancialGoalRepository(AppDatabase.getInstance(app));
    goals = repository.dao.goals();
    contributions = repository.dao.contributions();
  }
}
