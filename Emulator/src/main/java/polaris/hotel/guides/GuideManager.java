package polaris.hotel.guides;

import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import polaris.Emulator;
import polaris.hotel.achievements.AchievementManager;
import polaris.hotel.users.User;
import polaris.messages.ServerMessage;
import polaris.messages.outgoing.MessageComposer;
import polaris.messages.outgoing.guides.GuideSessionAttachedComposer;
import polaris.messages.outgoing.guides.GuideSessionDetachedComposer;
import polaris.messages.outgoing.guides.GuideSessionEndedComposer;
import polaris.messages.outgoing.guides.GuideSessionErrorComposer;
import polaris.messages.outgoing.guides.GuideSessionStartedComposer;
import polaris.messages.outgoing.guides.GuideToolsComposer;
import polaris.threading.runnables.GuardianTicketFindMoreSlaves;
import polaris.threading.runnables.GuideFindNewHelper;

public class GuideManager {
    private final Set<GuideTour> activeTours;
    private final Set<GuardianTicket> activeTickets;
    private final Set<GuardianTicket> closedTickets;
    private final Map<User, Boolean> activeHelpers;
    /** The helpers on duty who only take tours ("Tour requests" ticked, "Help requests" not). */
    private final Set<User> tourOnlyHelpers;

    private final Map<User, GuardianTicket> activeGuardians;
    private final Map<Integer, Integer> tourRequestTiming;

    public GuideManager() {
        // Each collection is its own monitor: the loops below lock it, and a synchronized wrapper makes the
        // single puts and removes that ran outside those locks (logout, going on duty) take the same one.
        this.activeTours = Collections.synchronizedSet(new HashSet<>());
        this.activeTickets = Collections.synchronizedSet(new HashSet<>());
        this.closedTickets = Collections.synchronizedSet(new HashSet<>());
        this.activeHelpers = Collections.synchronizedMap(new HashMap<>());
        this.tourOnlyHelpers = Collections.synchronizedSet(new HashSet<>());
        this.activeGuardians = Collections.synchronizedMap(new HashMap<>());
        this.tourRequestTiming = Collections.synchronizedMap(new HashMap<>());
    }

    public void userLogsOut(User user) {
        GuideTour tour = this.getActiveGuideTourByUser(user);

        if (tour != null) {
            this.leaveTour(tour, user);
        }

        this.activeHelpers.remove(user);
        this.tourOnlyHelpers.remove(user);

        GuardianTicket ticket = this.getTicketForGuardian(user);

        if (ticket != null) {
            ticket.removeGuardian(user);
        }

        this.activeGuardians.remove(user);
    }

    public void setOnGuide(User user, boolean onDuty) {
        if (onDuty) {
            this.activeHelpers.putIfAbsent(user, false);
        } else {
            GuideTour tour = this.getActiveGuideTourByUser(user);

            if (tour != null) return;

            this.activeHelpers.remove(user);
            this.tourOnlyHelpers.remove(user);
        }
    }

    /** Goes on duty for the requests the guide ticked: help requests bring tours along, tours alone only tours. */
    public void setOnGuide(User user, boolean tourRequests, boolean helpRequests) {
        if (!tourRequests && !helpRequests) return;

        if (helpRequests) {
            this.tourOnlyHelpers.remove(user);
        } else {
            this.tourOnlyHelpers.add(user);
        }

        this.setOnGuide(user, true);
    }

    /** Offers the tour to the next free guide; without one the newcomer is told and the tour is dropped. */
    public boolean findHelper(GuideTour tour) {
        synchronized (this.activeTours) {
            synchronized (this.activeHelpers) {
                for (Map.Entry<User, Boolean> set : this.activeHelpers.entrySet()) {
                    if (!set.getValue()) {
                        // A guide on duty is never matched to their own request.
                        if (isOwnRequest(tour, set.getKey())) continue;

                        if (!tour.isTourRequest() && this.tourOnlyHelpers.contains(set.getKey())) continue;

                        if (this.getActiveGuideTourByUser(set.getKey()) != null) continue;

                        if (!tour.hasDeclined(set.getKey().getUserInfo().getId())) {
                            tour.checkSum++;
                            tour.setHelper(set.getKey());
                            send(set.getKey(), new GuideSessionAttachedComposer(tour, true));
                            send(tour.getNoob(), new GuideSessionAttachedComposer(tour, false));
                            Emulator.getThreading().run(new GuideFindNewHelper(tour, set.getKey()), 60000);
                            this.activeTours.add(tour);
                            return true;
                        }
                    }
                }
            }

            this.dropUnstarted(tour);
        }

        send(tour.getNoob(), new GuideSessionErrorComposer(GuideSessionErrorComposer.NO_HELPERS_AVAILABLE));

        return false;
    }

    public void declineTour(GuideTour tour) {
        synchronized (this.activeTours) {
            User helper = tour.getHelper();

            if (helper == null || tour.isStarted() || tour.isEnded()) return;

            tour.addDeclinedHelper(helper.getUserInfo().getId());
            tour.setHelper(null);
            send(helper, new GuideSessionEndedComposer(GuideSessionEndedComposer.HELP_CASE_CLOSED));
            send(helper, new GuideSessionDetachedComposer());
            this.findHelper(tour);
        }
    }

    static boolean isOwnRequest(GuideTour tour, User helper) {
        return helper == tour.getNoob()
                || (helper != null
                        && tour.getNoob() != null
                        && helper.getUserInfo().getId()
                                == tour.getNoob().getUserInfo().getId());
    }

    /** The guide let the time to accept run out: the same as declining, unless the offer changed meanwhile. */
    public void expireOffer(GuideTour tour, User helper, int checkSum) {
        synchronized (this.activeTours) {
            if (tour.checkSum == checkSum && tour.getHelper() == helper) this.declineTour(tour);
        }
    }

    /** The newcomer no longer wants the help they still wait for. */
    public void cancelRequest(GuideTour tour) {
        synchronized (this.activeTours) {
            if (tour.isEnded()) return;

            if (tour.isStarted()) {
                this.endSession(tour);
                return;
            }

            User helper = tour.getHelper();
            this.dropUnstarted(tour);
            send(tour.getNoob(), new GuideSessionDetachedComposer());
            this.releaseHelper(helper, GuideSessionEndedComposer.HELP_CASE_CLOSED);
        }
    }

    /** One side of the tour left the hotel: an offer passes on, a session ends as disconnected for the other side. */
    private void leaveTour(GuideTour tour, User user) {
        synchronized (this.activeTours) {
            if (tour.isStarted()) {
                this.endSession(tour, GuideSessionEndedComposer.SOMETHING_WRONG);
            } else if (tour.getNoob() == user) {
                this.cancelRequest(tour);
            } else {
                this.activeHelpers.remove(user);
                this.declineTour(tour);
            }
        }
    }

    /** A tour no guide accepted leaves nothing to rate: it kept the newcomer from asking again for five minutes. */
    private void dropUnstarted(GuideTour tour) {
        tour.end();
        this.activeTours.remove(tour);
        tour.finish();
    }

    private void releaseHelper(User helper, int reason) {
        if (helper == null) return;

        this.activeHelpers.computeIfPresent(helper, (key, value) -> false);
        send(helper, new GuideSessionEndedComposer(reason));
        send(helper, new GuideSessionDetachedComposer());
        send(helper, new GuideToolsComposer(true));
    }

    private static void send(User user, MessageComposer message) {
        if (user != null && user.getClient() != null) user.getClient().sendResponse(message);
    }

    /** Ended tours of this newcomer that still wait for a recommendation are written off: they ask for new help. */
    public void forgetEndedTours(User noob) {
        synchronized (this.activeTours) {
            for (GuideTour tour : new HashSet<>(this.activeTours)) {
                if (tour.isEnded() && tour.getNoob() == noob) {
                    this.activeTours.remove(tour);
                    tour.finish();
                }
            }
        }
    }

    public void startSession(GuideTour tour, User helper) {
        synchronized (this.activeTours) {
            synchronized (this.activeHelpers) {
                if (tour.isStarted() || tour.isEnded() || tour.getHelper() != helper) return;

                this.activeHelpers.put(helper, true);
                tour.markStarted();

                ServerMessage message = new GuideSessionStartedComposer(tour).compose();
                tour.getNoob().getClient().sendResponse(message);
                tour.getHelper().getClient().sendResponse(message);
                tour.checkSum++;
                this.tourRequestTiming.put(tour.getStartTime(), Emulator.getIntUnixTimestamp());
            }
        }
    }

    public void endSession(GuideTour tour) {
        this.endSession(tour, GuideSessionEndedComposer.HELP_CASE_CLOSED);
    }

    private void endSession(GuideTour tour, int reason) {
        synchronized (this.activeTours) {
            synchronized (this.activeHelpers) {
                send(tour.getNoob(), new GuideSessionEndedComposer(reason));
                tour.end();
                this.releaseHelper(tour.getHelper(), reason);
            }
        }
    }

    /**
     * The newcomer's answer after the tour ended. A tour still going on is left alone: it used to drop the tour while
     * the helper was still attached to it.
     */
    public void recommend(GuideTour tour, boolean recommend) {
        if (!tour.isEnded()) return;

        synchronized (this.activeTours) {
            if (!this.activeTours.contains(tour)) return;

            tour.setWouldRecommend(recommend ? GuideRecommendStatus.YES : GuideRecommendStatus.NO);
            tour.getNoob().getClient().sendResponse(new GuideSessionDetachedComposer());
            AchievementManager.progressAchievement(
                    tour.getNoob(),
                    Emulator.getGameEnvironment().getAchievementManager().getAchievement("GuideFeedbackGiver"));

            this.activeTours.remove(tour);
            tour.finish();
        }
    }

    public GuideTour getGuideTourByHelper(User helper) {
        synchronized (this.activeTours) {
            for (GuideTour tour : this.activeTours) {
                if (!tour.isEnded() && tour.getHelper() == helper) {
                    return tour;
                }
            }
        }

        return null;
    }

    public GuideTour getGuideTourByNoob(User noob) {
        synchronized (this.activeTours) {
            for (GuideTour tour : this.activeTours) {
                if (tour.getNoob() == noob) {
                    return tour;
                }
            }
        }

        return null;
    }

    /**
     * The tour the user takes part in that is still going on. An ended tour stays listed until its recommendation
     * or the cleanup, and the chat and the report used to keep working on it - messages to the former helper, and
     * a moderation ticket for every report packet.
     */
    public GuideTour getActiveGuideTourByUser(User user) {
        synchronized (this.activeTours) {
            for (GuideTour tour : this.activeTours) {
                if (!tour.isEnded() && (tour.getHelper() == user || tour.getNoob() == user)) {
                    return tour;
                }
            }
        }

        return null;
    }

    /** Ends a tour that one side reported: one report per tour, and the helper is free again. */
    public boolean endReportedSession(GuideTour tour) {
        synchronized (this.activeTours) {
            synchronized (this.activeHelpers) {
                if (tour.isEnded()) return false;

                tour.end();

                if (tour.getHelper() != null) this.activeHelpers.put(tour.getHelper(), false);

                return true;
            }
        }
    }

    public GuideTour getGuideTourByUser(User user) {
        synchronized (this.activeTours) {
            for (GuideTour tour : this.activeTours) {
                if (tour.getHelper() == user || tour.getNoob() == user) {
                    return tour;
                }
            }
        }

        return null;
    }

    public int getGuidesCount() {
        return this.activeHelpers.size();
    }

    public int getGuardiansCount() {
        return this.activeGuardians.size();
    }

    public boolean activeGuardians() {
        return this.activeGuardians.size() > 0;
    }

    public int getAverageWaitingTime() {
        synchronized (this.tourRequestTiming) {
            int total = 0;

            if (this.tourRequestTiming.isEmpty()) return 5;

            for (Map.Entry<Integer, Integer> set : this.tourRequestTiming.entrySet()) {
                total += (set.getValue() - set.getKey());
            }

            return total / this.tourRequestTiming.size();
        }
    }

    public void addGuardianTicket(GuardianTicket ticket) {
        synchronized (this.activeTickets) {
            this.activeTickets.add(ticket);

            this.findGuardians(ticket);
        }
    }

    public void findGuardians(GuardianTicket ticket) {
        synchronized (this.activeGuardians) {
            int count = ticket.getVotedCount();

            Set<User> selectedGuardians = new HashSet<>();

            for (Map.Entry<User, GuardianTicket> set : this.activeGuardians.entrySet()) {
                if (count == 5) break;

                if (set.getKey() == ticket.getReporter() || set.getKey() == ticket.getReported()) continue;

                if (set.getValue() == null) {
                    if (ticket.getVoteForGuardian(set.getKey()) == null) {
                        ticket.requestToVote(set.getKey());

                        selectedGuardians.add(set.getKey());
                    }
                }

                count++;
            }

            for (User user : selectedGuardians) {
                this.activeGuardians.put(user, ticket);
            }

            if (count < 5) {
                Emulator.getThreading().run(new GuardianTicketFindMoreSlaves(ticket), 3000);
            }
        }
    }

    public void acceptTicket(User guardian, boolean accepted) {
        GuardianTicket ticket = this.getTicketForGuardian(guardian);

        if (ticket != null) {
            if (!accepted) {
                ticket.removeGuardian(guardian);
                this.findGuardians(ticket);
                this.activeGuardians.put(guardian, null);
            } else {
                ticket.addGuardian(guardian);
                this.activeGuardians.put(guardian, ticket);
            }
        }
    }

    /** The guardian left their review: their vote stays counted and they are free for the next one. */
    public void detachGuardian(User guardian) {
        synchronized (this.activeGuardians) {
            GuardianTicket ticket = this.activeGuardians.get(guardian);

            if (ticket == null) return;

            ticket.detachGuardian(guardian);
            this.activeGuardians.put(guardian, null);
        }
    }

    public GuardianTicket getTicketForGuardian(User guardian) {
        synchronized (this.activeGuardians) {
            return this.activeGuardians.get(guardian);
        }
    }

    public GuardianTicket getRecentTicket(User reporter) {
        GuardianTicket ticket = null;

        synchronized (this.activeTickets) {
            for (GuardianTicket t : this.activeTickets) {
                if (t.getReporter() == reporter) {
                    return t;
                }
            }
        }

        synchronized (this.closedTickets) {
            for (GuardianTicket t : this.closedTickets) {
                if (t.getReporter() != reporter) continue;

                if (ticket == null
                        || Emulator.getIntUnixTimestamp() - (t.getDate().getTime() / 1000)
                                < Emulator.getIntUnixTimestamp()
                                        - (ticket.getDate().getTime() / 1000)) {
                    ticket = t;
                }
            }
        }

        return ticket;
    }

    public GuardianTicket getOpenReportedUserTicket(User reported) {
        synchronized (this.activeTickets) {
            for (GuardianTicket t : this.activeTickets) {
                if (t.getReported() == reported) {
                    return t;
                }
            }
        }

        return null;
    }

    public void closeTicket(GuardianTicket ticket) {
        synchronized (this.activeTickets) {
            this.activeTickets.remove(ticket);
        }

        synchronized (this.closedTickets) {
            this.closedTickets.add(ticket);
        }

        Set<User> toUpdate = new HashSet<>();

        synchronized (this.activeGuardians) {
            for (Map.Entry<User, GuardianTicket> set : this.activeGuardians.entrySet()) {
                if (set.getValue() == ticket) {
                    toUpdate.add(set.getKey());
                }
            }

            for (User user : toUpdate) {
                this.activeGuardians.put(user, null);
            }
        }
    }

    public void setOnGuardian(User user, boolean onDuty) {
        if (onDuty) {
            this.activeGuardians.put(user, null);
        } else {
            GuardianTicket ticket = this.getTicketForGuardian(user);

            if (ticket != null) {
                ticket.removeGuardian(user);
            }

            this.activeGuardians.remove(user);
        }
    }

    public void cleanup() {
        synchronized (this.activeTours) {
            Set<GuideTour> tours = new HashSet<>();
            for (GuideTour tour : this.activeTours) {
                if (tour.isEnded() && (Emulator.getIntUnixTimestamp() - tour.getEndTime() > 300)) {
                    tours.add(tour);
                }
            }

            for (GuideTour tour : tours) {
                this.activeTours.remove(tour);
                tour.finish();
            }
        }

        synchronized (this.activeTickets) {
            Set<GuardianTicket> tickets = new HashSet<>();

            for (GuardianTicket ticket : this.closedTickets) {
                if (Emulator.getIntUnixTimestamp() - (ticket.getDate().getTime() / 1000) > 15 * 60) {
                    tickets.add(ticket);
                }
            }

            for (GuardianTicket ticket : tickets) {
                this.closedTickets.remove(ticket);
            }
        }
    }
}
