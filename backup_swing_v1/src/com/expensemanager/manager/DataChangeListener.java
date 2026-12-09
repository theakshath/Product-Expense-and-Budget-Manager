package com.expensemanager.manager;

/**
 * Observer interface notified whenever financial data or settings change.
 */
public interface DataChangeListener {
    void onDataChanged();
}
