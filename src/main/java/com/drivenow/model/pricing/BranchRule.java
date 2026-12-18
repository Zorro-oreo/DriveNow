package com.drivenow.model.pricing;

import com.drivenow.model.Branch;
import com.drivenow.model.Reservation;

/**
 * Multiplier that depends on the pickup branch (for example Hurghada x1.15).
 */
public class BranchRule extends PricingRule {

    private final Branch branch;

    public BranchRule(int id, double multiplier, Branch branch) {
        super(id, multiplier);
        this.branch = branch;
    }

    @Override
    public boolean appliesTo(Reservation reservation) {
        if (reservation == null || reservation.getPickupBranch() == null || branch == null) {
            return false;
        }
        return reservation.getPickupBranch().getId() == branch.getId();
    }

    @Override
    public String describe() {
        String branchName = branch == null ? "Branch" : branch.getName();
        return String.format("Branch rule: %s (x%.2f)", branchName, getMultiplier());
    }

    public Branch getBranch() {
        return branch;
    }
}
