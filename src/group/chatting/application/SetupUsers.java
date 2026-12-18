package group.chatting.application;

/** Run ONCE after creating the tables: adds the three users, the "Minor Project" group and its members. */
public class SetupUsers {
    public static void main(String[] args) throws Exception {
        DatabaseManager db = new DatabaseManager();

        int govind = db.createUser("govind", "Govind Kevat", "govind123");
        int jayant = db.createUser("jayant", "Jayant Awasthi", "jayant123");
        int mukesh = db.createUser("mukesh", "Mukesh Patidar", "mukesh123");

        int group = db.createGroup("Minor Project", mukesh);
        db.addMember(group, govind);
        db.addMember(group, jayant);
        db.addMember(group, mukesh);

        System.out.println("Setup done. Logins: govind/govind123, jayant/jayant123, mukesh/mukesh123");
        System.exit(0);
    }
}
