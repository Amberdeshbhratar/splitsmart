package com.amber.splitsmart.group;

import com.amber.splitsmart.user.AppUser;
import jakarta.persistence.*;
import java.util.HashSet;
import java.util.Set;
import org.hibernate.annotations.ColumnDefault;

@Entity
@Table(name = "expense_groups")
public class ExpenseGroup {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @Column(nullable = false) private String name;
    @ManyToOne(optional = false) private AppUser createdBy;
    /** Null for groups saved before admins existed; their creator is the admin. */
    @ManyToOne private AppUser admin;
    @Column(nullable = false) @ColumnDefault("false") private boolean archived;
    @ManyToMany
    @JoinTable(name = "group_members", joinColumns = @JoinColumn(name = "group_id"), inverseJoinColumns = @JoinColumn(name = "user_id"))
    private Set<AppUser> members = new HashSet<>();
    protected ExpenseGroup() { }
    public ExpenseGroup(String name, AppUser createdBy) { this.name = name; this.createdBy = createdBy; this.admin = createdBy; members.add(createdBy); }
    public Long getId() { return id; }
    public String getName() { return name; }
    public void rename(String name) { this.name = name; }
    public boolean isArchived() { return archived; }
    public void setArchived(boolean archived) { this.archived = archived; }
    public AppUser getAdmin() { return admin != null ? admin : createdBy; }
    public void setAdmin(AppUser admin) { this.admin = admin; }
    public Set<AppUser> getMembers() { return members; }
    public void addMember(AppUser member) { if (!hasMember(member.getId())) members.add(member); }
    public void removeMember(Long userId) { members.removeIf(member -> member.getId().equals(userId)); }
    public boolean hasMember(Long userId) { return members.stream().anyMatch(member -> member.getId().equals(userId)); }
}
