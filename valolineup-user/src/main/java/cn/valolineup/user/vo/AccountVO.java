package cn.valolineup.user.vo;

public class AccountVO {

    private Integer balance;
    private Integer totalEarned;
    private boolean checkedToday;

    public AccountVO() {
    }

    public AccountVO(Integer balance, Integer totalEarned, boolean checkedToday) {
        this.balance = balance;
        this.totalEarned = totalEarned;
        this.checkedToday = checkedToday;
    }

    public Integer getBalance() { return balance; }
    public void setBalance(Integer balance) { this.balance = balance; }
    public Integer getTotalEarned() { return totalEarned; }
    public void setTotalEarned(Integer totalEarned) { this.totalEarned = totalEarned; }
    public boolean isCheckedToday() { return checkedToday; }
    public void setCheckedToday(boolean checkedToday) { this.checkedToday = checkedToday; }
}
