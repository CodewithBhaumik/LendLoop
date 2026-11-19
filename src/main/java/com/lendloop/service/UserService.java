package com.lendloop.service;

import com.lendloop.dao.CampusLocationDao;
import com.lendloop.dao.DepartmentDao;
import com.lendloop.dao.ItemDao;
import com.lendloop.dao.ReviewDao;
import com.lendloop.dao.StatsDao;
import com.lendloop.dao.UserDao;
import com.lendloop.model.CampusLocation;
import com.lendloop.model.Department;
import com.lendloop.model.Item;
import com.lendloop.model.Review;
import com.lendloop.model.User;
import com.lendloop.model.UserStats;
import com.lendloop.utils.ImageUtil;
import com.lendloop.utils.ValidationUtil;

import java.io.File;
import java.io.IOException;
import java.util.List;

/** Profiles, public seller pages, reputation and reference data. */
public class UserService {

    /** Everything shown on a student's public profile. */
    public record PublicProfile(User user, UserStats stats, List<Review> reviews, List<Item> listings) {
    }

    private final UserDao userDao;
    private final DepartmentDao departmentDao;
    private final CampusLocationDao locationDao;
    private final StatsDao statsDao;
    private final ReviewDao reviewDao;
    private final ItemDao itemDao;
    private final Session session;

    public UserService(UserDao userDao, DepartmentDao departmentDao, CampusLocationDao locationDao, StatsDao statsDao,
                       ReviewDao reviewDao, ItemDao itemDao, Session session) {
        this.userDao = userDao;
        this.departmentDao = departmentDao;
        this.locationDao = locationDao;
        this.statsDao = statsDao;
        this.reviewDao = reviewDao;
        this.itemDao = itemDao;
        this.session = session;
    }

    public User getUser(int userId) {
        session.require();
        return userDao.findById(userId).orElseThrow(() -> new ServiceException("This user could not be found."));
    }

    /** The signed-in user, freshly loaded (picks up verification or restriction changes). */
    public User me() {
        User fresh = getUser(session.require().getId());
        session.refresh(fresh);
        return fresh;
    }

    public UserStats stats(int userId) {
        session.require();
        return statsDao.userStats(userId);
    }

    public UserStats myStats() {
        return statsDao.userStats(session.require().getId());
    }

    public List<Review> reviews(int userId) {
        session.require();
        return reviewDao.findForUser(userId);
    }

    /** A seller / lender page any signed-in student can open. Contact details are not included. */
    public PublicProfile publicProfile(int userId) {
        User me = session.require();
        User user = userDao.findPublicProfile(userId).orElseThrow(() -> new ServiceException("This user could not be found."));
        if (user.isSuspended() && !me.isAdmin()) {
            throw new ServiceException("This profile is not available.");
        }
        if (me.getId() != userId && !me.isAdmin()) {
            user.setPhone(null);
            user.setEmail(null);
        }
        return new PublicProfile(user, statsDao.userStats(userId), reviewDao.findForUser(userId),
                itemDao.findPublicByOwner(userId, me.getId()));
    }

    public List<Department> departments() {
        return departmentDao.findAll();
    }

    public List<CampusLocation> locations() {
        return locationDao.findAll();
    }

    public User updateProfile(String fullName, Integer departmentId, Integer yearOfStudy, String phone, Integer hostelId,
                              String bio) {
        User me = session.require();
        String name = fullName == null ? "" : fullName.trim().replaceAll("\\s+", " ");
        if (!ValidationUtil.isValidName(name)) {
            throw new ServiceException("Enter a valid full name.");
        }
        if (!ValidationUtil.isValidPhone(phone) || (!me.isAdmin() && ValidationUtil.isBlank(phone))) {
            throw new ServiceException("Enter a valid contact number, e.g. +91 98765 43210.");
        }
        if (bio != null && bio.trim().length() > 300) {
            throw new ServiceException("Keep your bio under 300 characters.");
        }
        if (!me.isAdmin() && (yearOfStudy == null || yearOfStudy < 1 || yearOfStudy > 6)) {
            throw new ServiceException("Select your academic year.");
        }
        User updated = getUser(me.getId());
        updated.setFullName(name);
        updated.setDepartmentId(departmentId);
        updated.setYearOfStudy(yearOfStudy);
        updated.setPhone(ValidationUtil.trimToNull(phone));
        updated.setHostelLocationId(hostelId);
        updated.setBio(ValidationUtil.trimToNull(bio));
        userDao.updateProfile(updated);
        User fresh = getUser(me.getId());
        session.refresh(fresh);
        return fresh;
    }

    public User updateAvatar(File imageFile) {
        User me = session.require();
        String path;
        try {
            path = ImageUtil.storeUpload(imageFile);
        } catch (IOException e) {
            throw new ServiceException(e.getMessage());
        }
        userDao.updateAvatar(me.getId(), path);
        User fresh = getUser(me.getId());
        session.refresh(fresh);
        return fresh;
    }

    public User removeAvatar() {
        User me = session.require();
        userDao.updateAvatar(me.getId(), null);
        User fresh = getUser(me.getId());
        session.refresh(fresh);
        return fresh;
    }
}
