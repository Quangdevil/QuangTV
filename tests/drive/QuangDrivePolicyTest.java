package app.tvviewer.player;
public final class QuangDrivePolicyTest {
    static void check(boolean value){if(!value)throw new AssertionError();}
    public static void main(String[] args){
        QuangDrivePolicy p=new QuangDrivePolicy();
        check(p.acquire(0));check(!p.acquire(119999));check(p.acquire(120000));check(p.acquire(240000));check(!p.acquire(360000));check(p.acquire(900000));
        QuangDrivePolicy restored=new QuangDrivePolicy(p.windowStart(),p.lastAttempt(),p.attempts());
        check(!restored.acquire(900001));check(!restored.acquire(100));check(restored.acquire(1020000));
        check(!QuangDrivePolicy.matches("","","",""));
        check(QuangDrivePolicy.matches("id","Đăng nhập","id","Đăng nhập"));
        check(!QuangDrivePolicy.matches("id","Đăng nhập","id","Xóa tài khoản"));
        check(!QuangDrivePolicy.matches("id","","different",""));
        check(QuangDrivePolicy.matches("id","  Đăng\nnhập ","id","ĐĂNG NHẬP"));
        System.out.println("PASS: bounded retries and exact selectors");
    }
}
