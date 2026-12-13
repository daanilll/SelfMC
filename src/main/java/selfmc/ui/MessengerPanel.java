package selfmc.ui;

import selfmc.cloud.AuthService;
import selfmc.cloud.CloudConfig;
import selfmc.cloud.CloudSyncService;
import selfmc.cloud.E2E;
import selfmc.i18n.I18n;
import selfmc.model.AppConfig;
import selfmc.util.Json;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

public class MessengerPanel extends JPanel {
    private final AppConfig config;
    private final AuthService auth;
    private final CloudSyncService cloud;
    private final Runnable onChange;

    private final CardLayout rootCards = new CardLayout();
    private final JPanel root = new JPanel(rootCards);

    // locked UI
    private final JButton lockedSignInBtn = Theme.primaryButton(I18n.getLocale().get("messenger.sign_in"));

    // chat UI
    private final DefaultListModel<FriendItem> friendsModel = new DefaultListModel<>();
    private final JList<FriendItem> friendsList = new JList<>(friendsModel);
    private final JPanel requestsContainer = new JPanel();
    private final JTextField addField = Theme.textField();
    private final JLabel myCodeLabel = Theme.label("", 12f, Theme.MUTED);
    private final JLabel chatTitle = Theme.title(I18n.getLocale().get("messenger.no_chat"), 18f);
    private final JLabel chatStatus = Theme.label(" ", 12f, Theme.MUTED);
    private final JPanel messagesPanel = new JPanel();
    private final JScrollPane messagesScroll;
    private final JTextField inputField = Theme.textField();
    private final JButton sendBtn = Theme.primaryButton(I18n.getLocale().get("messenger.send"));
    private final JButton addBtn = Theme.secondaryButton(I18n.getLocale().get("messenger.add"));
    private final JButton removeFriendBtn = Theme.dangerButton(I18n.getLocale().get("messenger.remove_friend"));
    private final JButton clearHistoryMeBtn = Theme.secondaryButton(I18n.getLocale().get("messenger.clear_for_me"));
    private final JButton clearHistoryBothBtn = Theme.secondaryButton(I18n.getLocale().get("messenger.clear_for_both_short"));
    private final JToggleButton friendsTabBtn = new JToggleButton(I18n.getLocale().get("messenger.tab_friends"));
    private final JToggleButton requestsTabBtn = new JToggleButton(I18n.getLocale().get("messenger.tab_requests"));
    private final CardLayout leftCards = new CardLayout();
    private final JPanel leftListArea = new JPanel(leftCards);

    private final HttpClient http = HttpClient.newHttpClient();
    private javax.swing.Timer pollTimer;
    private volatile String selectedFriendUid = null;
    private volatile String selectedFriendName = null;
    private volatile String selectedFriendPubKey = null;
    private volatile long lastSendMs = 0L;
    private final Set<String> seenMsgIds = new HashSet<>();
    private final AtomicBoolean polling = new AtomicBoolean(false);
    private volatile int incomingRequestCount = 0;

    private static class FriendItem {
        String uid; String name; String code; String pubKey; String status; // accepted/pending_out
        FriendItem(String uid, String name, String code, String pubKey, String status) {
            this.uid = uid; this.name = name; this.code = code; this.pubKey = pubKey; this.status = status;
        }
        public String toString() {
            String n = (name == null || name.isBlank()) ? uid : name;
            if ("pending_out".equals(status)) return n + "  [" + I18n.getLocale().get("messenger.pending_short") + "]";
            if (code != null && !code.isBlank()) return n + "  (" + code + ")";
            return n;
        }
    }

    public MessengerPanel(AppConfig config, AuthService auth, CloudSyncService cloud, Runnable onChange) {
        this.config = config; this.auth = auth; this.cloud = cloud; this.onChange = onChange;
        setOpaque(false);
        setLayout(new BorderLayout());
        setBorder(new EmptyBorder(24, 24, 24, 24));

        root.setOpaque(false);
        root.add(buildLocked(), "locked");
        root.add(buildChatUi(), "chat");
        add(root, BorderLayout.CENTER);

        messagesScroll = new JScrollPane(messagesPanel);
        Theme.styleScrollPane(messagesScroll);
        messagesScroll.setBorder(BorderFactory.createLineBorder(Theme.CARD_BORDER));
        messagesScroll.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        messagesScroll.getVerticalScrollBar().setUnitIncrement(16);

        rebuildChatCenter();
        refreshAuthState();
    }

    private JPanel buildLocked() {
        JPanel p = new JPanel(new GridBagLayout());
        p.setOpaque(false);
        JPanel card = Theme.card();
        card.setLayout(new BoxLayout(card, BoxLayout.Y_AXIS));
        card.setBorder(new EmptyBorder(28, 28, 28, 28));
        JLabel t = Theme.title(I18n.getLocale().get("messenger.locked_title"), 24f);
        t.setAlignmentX(Component.LEFT_ALIGNMENT);
        JLabel s = Theme.label(I18n.getLocale().get("messenger.locked_text"), 14f, Theme.MUTED);
        s.setAlignmentX(Component.LEFT_ALIGNMENT);
        lockedSignInBtn.setAlignmentX(Component.LEFT_ALIGNMENT);
        lockedSignInBtn.addActionListener(e -> doSignIn());
        card.add(t); card.add(Box.createVerticalStrut(10)); card.add(s); card.add(Box.createVerticalStrut(18)); card.add(lockedSignInBtn);
        p.add(card);
        return p;
    }

    private JPanel chatCenterHolder = new JPanel(new BorderLayout());

    private JPanel buildChatUi() {
        JPanel wrap = new JPanel(new BorderLayout(14, 0));
        wrap.setOpaque(false);

        JPanel left = Theme.card();
        left.setLayout(new BorderLayout(0, 10));
        left.setBorder(new EmptyBorder(14, 14, 14, 14));
        left.setPreferredSize(new Dimension(320, 0));

        JPanel leftTop = new JPanel();
        leftTop.setOpaque(false);
        leftTop.setLayout(new BoxLayout(leftTop, BoxLayout.Y_AXIS));
        JLabel title = Theme.title(I18n.getLocale().get("messenger.title"), 22f);
        title.setAlignmentX(Component.LEFT_ALIGNMENT);
        myCodeLabel.setAlignmentX(Component.LEFT_ALIGNMENT);
        leftTop.add(title); leftTop.add(Box.createVerticalStrut(6)); leftTop.add(myCodeLabel); leftTop.add(Box.createVerticalStrut(12));

        JLabel addLbl = Theme.label(I18n.getLocale().get("messenger.add_hint"), 12f, Theme.MUTED);
        addLbl.setAlignmentX(Component.LEFT_ALIGNMENT);
        leftTop.add(addLbl); leftTop.add(Box.createVerticalStrut(6));
        JPanel addRow = new JPanel(new BorderLayout(8, 0));
        addRow.setOpaque(false); addRow.setAlignmentX(Component.LEFT_ALIGNMENT); addRow.setMaximumSize(new Dimension(Integer.MAX_VALUE, 40));
        addField.putClientProperty("JTextField.placeholderText", I18n.getLocale().get("messenger.add_placeholder"));
        addRow.add(addField, BorderLayout.CENTER);
        addBtn.addActionListener(e -> sendFriendRequest());
        addRow.add(addBtn, BorderLayout.EAST);
        leftTop.add(addRow); leftTop.add(Box.createVerticalStrut(10));

        JPanel tabs = new JPanel(new GridLayout(1,2,6,0));
        tabs.setOpaque(false); tabs.setAlignmentX(Component.LEFT_ALIGNMENT); tabs.setMaximumSize(new Dimension(Integer.MAX_VALUE, 36));
        styleToggle(friendsTabBtn); styleToggle(requestsTabBtn);
        ButtonGroup bg = new ButtonGroup(); bg.add(friendsTabBtn); bg.add(requestsTabBtn);
        friendsTabBtn.setSelected(true);
        friendsTabBtn.addActionListener(e -> leftCards.show(leftListArea, "friends"));
        requestsTabBtn.addActionListener(e -> leftCards.show(leftListArea, "requests"));
        tabs.add(friendsTabBtn); tabs.add(requestsTabBtn);
        leftTop.add(tabs);
        left.add(leftTop, BorderLayout.NORTH);

        friendsList.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        friendsList.setBackground(Theme.CARD); friendsList.setForeground(Theme.TEXT);
        friendsList.setSelectionBackground(Theme.SIDEBAR_ACTIVE); friendsList.setSelectionForeground(Theme.TEXT);
        friendsList.setFont(Theme.font(14f)); friendsList.setFixedCellHeight(38);
        friendsList.addListSelectionListener(e -> { if (e.getValueIsAdjusting()) return; openChat(friendsList.getSelectedValue()); });
        JScrollPane fl = new JScrollPane(friendsList); Theme.styleScrollPane(fl); fl.setBorder(BorderFactory.createLineBorder(Theme.CARD_BORDER));

        requestsContainer.setOpaque(false);
        requestsContainer.setLayout(new BoxLayout(requestsContainer, BoxLayout.Y_AXIS));
        JPanel reqWrap = new JPanel(new BorderLayout());
        reqWrap.setOpaque(false); reqWrap.add(requestsContainer, BorderLayout.NORTH);
        JScrollPane rl = new JScrollPane(reqWrap); Theme.styleScrollPane(rl); rl.setBorder(BorderFactory.createLineBorder(Theme.CARD_BORDER));
        rl.getVerticalScrollBar().setUnitIncrement(16);

        leftListArea.setOpaque(false);
        leftListArea.add(fl, "friends");
        leftListArea.add(rl, "requests");
        left.add(leftListArea, BorderLayout.CENTER);

        JButton refreshBtn = Theme.secondaryButton(I18n.getLocale().get("messenger.refresh"));
        refreshBtn.addActionListener(e -> { refreshFriendsAsync(); refreshRequestsAsync(); processOutgoingAcceptedAsync(); });
        JPanel leftBottom = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0)); leftBottom.setOpaque(false); leftBottom.add(refreshBtn);
        left.add(leftBottom, BorderLayout.SOUTH);

        JPanel right = Theme.card();
        right.setLayout(new BorderLayout(0, 10));
        right.setBorder(new EmptyBorder(14, 14, 14, 14));

        JPanel head = new JPanel(new BorderLayout(8,0)); head.setOpaque(false);
        JPanel headText = new JPanel(); headText.setOpaque(false); headText.setLayout(new BoxLayout(headText, BoxLayout.Y_AXIS));
        chatTitle.setAlignmentX(Component.LEFT_ALIGNMENT); chatStatus.setAlignmentX(Component.LEFT_ALIGNMENT);
        headText.add(chatTitle); headText.add(Box.createVerticalStrut(4)); headText.add(chatStatus);
        head.add(headText, BorderLayout.CENTER);
        removeFriendBtn.setVisible(false);
        removeFriendBtn.addActionListener(e -> removeSelectedFriend());
        clearHistoryMeBtn.setVisible(false);
        clearHistoryBothBtn.setVisible(false);
        clearHistoryMeBtn.addActionListener(e -> clearHistoryForSelected(false));
        clearHistoryBothBtn.addActionListener(e -> clearHistoryForSelected(true));
        JPanel headActions = new JPanel(new FlowLayout(FlowLayout.RIGHT,8,0)); headActions.setOpaque(false);
        headActions.add(clearHistoryMeBtn);
        headActions.add(clearHistoryBothBtn);
        headActions.add(removeFriendBtn);
        head.add(headActions, BorderLayout.EAST);
        right.add(head, BorderLayout.NORTH);

        messagesPanel.setOpaque(true); messagesPanel.setBackground(Theme.BG);
        messagesPanel.setLayout(new BoxLayout(messagesPanel, BoxLayout.Y_AXIS));
        messagesPanel.setBorder(new EmptyBorder(10, 10, 10, 10));
        chatCenterHolder.setOpaque(false);
        chatCenterHolder.add(new JLabel(""), BorderLayout.CENTER);
        right.add(chatCenterHolder, BorderLayout.CENTER);

        JPanel input = new JPanel(new BorderLayout(8, 0)); input.setOpaque(false);
        inputField.addActionListener(e -> sendMessage());
        sendBtn.addActionListener(e -> sendMessage());
        input.add(inputField, BorderLayout.CENTER); input.add(sendBtn, BorderLayout.EAST);
        right.add(input, BorderLayout.SOUTH);

        wrap.add(left, BorderLayout.WEST); wrap.add(right, BorderLayout.CENTER);
        return wrap;
    }

    private void styleToggle(JToggleButton b) {
        b.setFocusPainted(false);
        b.setFont(Theme.font(12f));
        b.setBackground(Theme.CARD);
        b.setForeground(Theme.TEXT);
        b.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(Theme.CARD_BORDER), new EmptyBorder(6,8,6,8)));
    }

    private void rebuildChatCenter() {
        chatCenterHolder.removeAll();
        chatCenterHolder.add(messagesScroll, BorderLayout.CENTER);
        chatCenterHolder.revalidate(); chatCenterHolder.repaint();
    }

    public void refreshAuthState() {
        boolean logged = auth != null && auth.isLoggedIn() && CloudConfig.isConfigured();
        rootCards.show(root, logged ? "chat" : "locked");
        if (logged) myCodeLabel.setText(I18n.getLocale().get("messenger.my_code", cloud.myFriendCode()));
        else stopPolling();
        updateRequestsTabLabel();
    }

    public void onShow() {
        refreshAuthState();
        if (auth != null && auth.isLoggedIn() && CloudConfig.isConfigured()) {
            ensureProfileAsync();
            refreshFriendsAsync();
            refreshRequestsAsync();
            processOutgoingAcceptedAsync();
            startPolling();
        }
    }

    private void doSignIn() {
        if (!CloudConfig.isConfigured()) {
            CloudConfig.saveTemplateIfMissing();
            JOptionPane.showMessageDialog(this, I18n.getLocale().get("settings.google_config_missing", CloudConfig.path().toString()), "Google", JOptionPane.WARNING_MESSAGE);
            return;
        }
        lockedSignInBtn.setEnabled(false);
        new Thread(() -> {
            try {
                auth.signInWithGoogle();
                try { cloud.syncLocalAccountsToCloud(config); } catch (Exception ignored) {}
                SwingUtilities.invokeLater(() -> { lockedSignInBtn.setEnabled(true); refreshAuthState(); onShow(); onChange.run(); });
            } catch (Exception ex) {
                SwingUtilities.invokeLater(() -> { lockedSignInBtn.setEnabled(true); JOptionPane.showMessageDialog(this, I18n.getLocale().get("settings.google_sign_in_failed", String.valueOf(ex.getMessage())), "Google", JOptionPane.WARNING_MESSAGE); });
            }
        }, "selfmc-google-signin").start();
    }

    private void ensureProfileAsync() {
        new Thread(() -> {
            try {
                String uid = auth.getSession().uid;
                String token = auth.getValidIdToken();
                E2E.KeyPairBundle kp = E2E.loadOrCreate(uid);
                Map<String, Object> profile = new HashMap<>();
                profile.put("uid", uid);
                profile.put("email", auth.getSession().email);
                profile.put("name", auth.getSession().displayName);
                String nick = config.getSelectedAccount() != null ? config.getSelectedAccount().getUsername() : null;
                profile.put("nick", nick);
                profile.put("code", cloud.friendCodeForUid(uid));
                profile.put("publicKey", kp.publicB64);
                profile.put("updatedAt", System.currentTimeMillis());
                putJson(db("/public_profiles/" + enc(uid)), profile, token);
                putJson(db("/friend_codes/" + enc(cloud.friendCodeForUid(uid))), uid, token);
            } catch (Exception ignored) {}
        }, "selfmc-profile-publish").start();
    }

    private void refreshFriendsAsync() {
        if (!auth.isLoggedIn() || !CloudConfig.isConfigured()) return;
        new Thread(() -> {
            try {
                String uid = auth.getSession().uid;
                String token = auth.getValidIdToken();
                Map<String, Object> map = getJson(db("/users/" + enc(uid) + "/friends"), token);
                List<FriendItem> list = new ArrayList<>();
                if (map != null) {
                    for (Object v : map.values()) {
                        Map<String, Object> o = Json.obj(v); if (o == null) continue;
                        String fuid = Json.getStr(o, "uid");
                        String name = Json.getStr(o, "name"); if (name == null || name.isBlank()) name = Json.getStr(o, "nick");
                        String code = Json.getStr(o, "code"); String pk = Json.getStr(o, "publicKey");
                        if (fuid == null || fuid.isBlank()) continue;
                        list.add(new FriendItem(fuid, name, code, pk, "accepted"));
                    }
                }
                // also show outgoing pending requests as disabled entries
                Map<String, Object> outReq = getJson(db("/users/" + enc(uid) + "/outgoing_requests"), token);
                if (outReq != null) {
                    for (Object v : outReq.values()) {
                        Map<String, Object> o = Json.obj(v); if (o == null) continue;
                        if (!"pending".equals(Json.getStr(o, "status"))) continue;
                        String fuid = Json.getStr(o, "uid");
                        String name = Json.getStr(o, "name"); String code = Json.getStr(o, "code");
                        if (fuid == null) continue;
                        boolean exists = false; for (FriendItem fi : list) if (fi.uid.equals(fuid)) { exists=true; break; }
                        if (!exists) list.add(new FriendItem(fuid, name, code, null, "pending_out"));
                    }
                }
                list.sort(Comparator.comparing(a -> (a.status + "|" + (a.name==null?"":a.name)).toLowerCase(Locale.ROOT)));
                SwingUtilities.invokeLater(() -> {
                    String keep = selectedFriendUid;
                    friendsModel.clear();
                    for (FriendItem f : list) friendsModel.addElement(f);
                    if (keep != null) {
                        for (int i = 0; i < friendsModel.size(); i++) if (keep.equals(friendsModel.get(i).uid)) { friendsList.setSelectedIndex(i); break; }
                    }
                });
            } catch (Exception e) {
                SwingUtilities.invokeLater(() -> chatStatus.setText(I18n.getLocale().get("messenger.error", safeMsg(e))));
            }
        }, "selfmc-friends-refresh").start();
    }

    private void refreshRequestsAsync() {
        if (!auth.isLoggedIn() || !CloudConfig.isConfigured()) return;
        new Thread(() -> {
            try {
                String uid = auth.getSession().uid;
                String token = auth.getValidIdToken();
                Map<String, Object> map = getJson(db("/friend_requests/" + enc(uid)), token);
                List<Map<String,Object>> reqs = new ArrayList<>();
                if (map != null) {
                    for (Object v : map.values()) {
                        Map<String,Object> o = Json.obj(v); if (o==null) continue;
                        if ("pending".equals(Json.getStr(o, "status"))) reqs.add(o);
                    }
                }
                reqs.sort((a,b)->Long.compare(Json.numLong(b.get("ts"),0L), Json.numLong(a.get("ts"),0L)));
                SwingUtilities.invokeLater(() -> { renderRequests(reqs); incomingRequestCount = reqs.size(); updateRequestsTabLabel(); });
            } catch (Exception ignored) { }
        }, "selfmc-requests-refresh").start();
    }

    private void updateRequestsTabLabel() {
        requestsTabBtn.setText(incomingRequestCount > 0 ? I18n.getLocale().get("messenger.tab_requests_count", incomingRequestCount) : I18n.getLocale().get("messenger.tab_requests"));
        friendsTabBtn.setText(I18n.getLocale().get("messenger.tab_friends"));
    }

    private void renderRequests(List<Map<String,Object>> reqs) {
        requestsContainer.removeAll();
        if (reqs.isEmpty()) {
            JLabel empty = Theme.label(I18n.getLocale().get("messenger.no_requests"), 13f, Theme.MUTED);
            empty.setBorder(new EmptyBorder(12,12,12,12));
            requestsContainer.add(empty);
        } else {
            for (Map<String,Object> r : reqs) {
                requestsContainer.add(requestRow(r));
                requestsContainer.add(Box.createVerticalStrut(8));
            }
        }
        requestsContainer.revalidate(); requestsContainer.repaint();
    }

    private JPanel requestRow(Map<String,Object> r) {
        final String fromUid = Json.getStr(r, "fromUid");
        String name0 = Json.getStr(r, "fromName"); if (name0 == null || name0.isBlank()) name0 = Json.getStr(r, "fromNick");
        final String name = name0;
        final String code = Json.getStr(r, "fromCode");
        final String pk = Json.getStr(r, "fromPublicKey");
        JPanel row = new JPanel(new BorderLayout(8,8));
        row.setOpaque(true); row.setBackground(Theme.SIDEBAR); row.setBorder(new EmptyBorder(10,10,10,10));
        row.setMaximumSize(new Dimension(Integer.MAX_VALUE, 90));
        String title = (name == null ? "?" : name) + (code != null && !code.isBlank() ? " ("+code+")" : "");
        JLabel l = Theme.label(I18n.getLocale().get("messenger.request_from", title), 13f, Theme.TEXT);
        row.add(l, BorderLayout.NORTH);
        JPanel actions = new JPanel(new FlowLayout(FlowLayout.LEFT,8,0)); actions.setOpaque(false);
        JButton accept = Theme.primaryButton(I18n.getLocale().get("messenger.accept"));
        JButton decline = Theme.secondaryButton(I18n.getLocale().get("messenger.decline"));
        accept.addActionListener(e -> acceptRequest(fromUid, name, code, pk));
        decline.addActionListener(e -> declineRequest(fromUid));
        actions.add(accept); actions.add(decline);
        row.add(actions, BorderLayout.SOUTH);
        return row;
    }

    private void sendFriendRequest() {
        String q = addField.getText() == null ? "" : addField.getText().trim();
        if (q.isEmpty() || !auth.isLoggedIn()) return;
        addBtn.setEnabled(false);
        new Thread(() -> {
            try {
                String token = auth.getValidIdToken();
                String myUid = auth.getSession().uid;
                String friendUid = null;
                Object codeHit = getRaw(db("/friend_codes/" + enc(q)), token);
                if (codeHit instanceof String s && !s.isBlank()) friendUid = s;
                if (friendUid == null) {
                    Map<String, Object> byNick = getJson(db("/usernames/" + enc(q.toLowerCase(Locale.ROOT))), token);
                    if (byNick != null) friendUid = Json.getStr(byNick, "uid");
                }
                if (friendUid == null || friendUid.isBlank()) throw new RuntimeException(I18n.getLocale().get("messenger.user_not_found"));
                if (friendUid.equals(myUid)) throw new RuntimeException(I18n.getLocale().get("messenger.cannot_add_self"));

                // if already friend
                Map<String, Object> existingFriend = getJson(db("/users/" + enc(myUid) + "/friends/" + enc(friendUid)), token);
                if (existingFriend != null && friendUid.equals(Json.getStr(existingFriend, "uid"))) {
                    throw new RuntimeException(I18n.getLocale().get("messenger.already_friend"));
                }

                Map<String, Object> myProf = getJson(db("/public_profiles/" + enc(myUid)), token);
                Map<String, Object> peerProf = getJson(db("/public_profiles/" + enc(friendUid)), token);
                String myName = myProf == null ? auth.getSession().displayName : Json.getStr(myProf, "nick");
                if (myName == null || myName.isBlank()) myName = myProf == null ? null : Json.getStr(myProf, "name");
                if (myName == null || myName.isBlank()) myName = auth.getSession().email;
                String peerName = peerProf == null ? null : Json.getStr(peerProf, "nick");
                if (peerName == null || peerName.isBlank()) peerName = peerProf == null ? null : Json.getStr(peerProf, "name");
                if (peerName == null || peerName.isBlank()) peerName = friendUid.substring(0, Math.min(8, friendUid.length()));

                Map<String, Object> req = new HashMap<>();
                req.put("fromUid", myUid);
                req.put("fromName", myName);
                req.put("fromNick", myName);
                req.put("fromCode", cloud.friendCodeForUid(myUid));
                req.put("fromPublicKey", myProf == null ? null : Json.getStr(myProf, "publicKey"));
                req.put("toUid", friendUid);
                req.put("toName", peerName);
                req.put("status", "pending");
                req.put("ts", System.currentTimeMillis());
                putJson(db("/friend_requests/" + enc(friendUid) + "/" + enc(myUid)), req, token);

                Map<String, Object> out = new HashMap<>();
                out.put("uid", friendUid);
                out.put("name", peerName);
                out.put("code", peerProf == null ? cloud.friendCodeForUid(friendUid) : Json.getStr(peerProf, "code"));
                out.put("status", "pending");
                out.put("ts", System.currentTimeMillis());
                putJson(db("/users/" + enc(myUid) + "/outgoing_requests/" + enc(friendUid)), out, token);

                SwingUtilities.invokeLater(() -> {
                    addField.setText(""); addBtn.setEnabled(true);
                    chatStatus.setText(I18n.getLocale().get("messenger.request_sent"));
                    refreshFriendsAsync();
                });
            } catch (Exception ex) {
                SwingUtilities.invokeLater(() -> { addBtn.setEnabled(true); JOptionPane.showMessageDialog(this, safeMsg(ex), I18n.getLocale().get("cloud.error_title"), JOptionPane.WARNING_MESSAGE); });
            }
        }, "selfmc-friend-request").start();
    }

    private void acceptRequest(String fromUid, String name, String code, String pubKey) {
        if (fromUid == null || !auth.isLoggedIn()) return;
        new Thread(() -> {
            try {
                String myUid = auth.getSession().uid;
                String token = auth.getValidIdToken();
                // add to my friends
                Map<String, Object> friend = new HashMap<>();
                friend.put("uid", fromUid);
                friend.put("name", name == null ? fromUid : name);
                friend.put("nick", name);
                friend.put("code", code);
                friend.put("publicKey", pubKey);
                friend.put("addedAt", System.currentTimeMillis());
                putJson(db("/users/" + enc(myUid) + "/friends/" + enc(fromUid)), friend, token);

                // mark request accepted so sender can add us
                patchJson(db("/friend_requests/" + enc(myUid) + "/" + enc(fromUid)), mapOf("status", "accepted", "acceptedAt", System.currentTimeMillis()), token);
                // also add request target->sender reverse info in request for sender convenience? sender can read own request.
                // cleanup outgoing marker on my side if any
                delete(db("/users/" + enc(myUid) + "/outgoing_requests/" + enc(fromUid)), token);

                SwingUtilities.invokeLater(() -> { chatStatus.setText(I18n.getLocale().get("messenger.request_accepted")); refreshFriendsAsync(); refreshRequestsAsync(); });
            } catch (Exception ex) {
                SwingUtilities.invokeLater(() -> JOptionPane.showMessageDialog(this, safeMsg(ex), I18n.getLocale().get("cloud.error_title"), JOptionPane.WARNING_MESSAGE));
            }
        }, "selfmc-accept-request").start();
    }

    private void declineRequest(String fromUid) {
        if (fromUid == null || !auth.isLoggedIn()) return;
        new Thread(() -> {
            try {
                String myUid = auth.getSession().uid;
                String token = auth.getValidIdToken();
                delete(db("/friend_requests/" + enc(myUid) + "/" + enc(fromUid)), token);
                SwingUtilities.invokeLater(() -> { chatStatus.setText(I18n.getLocale().get("messenger.request_declined")); refreshRequestsAsync(); });
            } catch (Exception ex) {
                SwingUtilities.invokeLater(() -> JOptionPane.showMessageDialog(this, safeMsg(ex), I18n.getLocale().get("cloud.error_title"), JOptionPane.WARNING_MESSAGE));
            }
        }, "selfmc-decline-request").start();
    }

    private void processOutgoingAcceptedAsync() {
        if (!auth.isLoggedIn() || !CloudConfig.isConfigured()) return;
        new Thread(() -> {
            try {
                String myUid = auth.getSession().uid;
                String token = auth.getValidIdToken();
                Map<String, Object> out = getJson(db("/users/" + enc(myUid) + "/outgoing_requests"), token);
                if (out == null) return;
                boolean changed = false;
                for (Object v : out.values()) {
                    Map<String, Object> o = Json.obj(v); if (o == null) continue;
                    String targetUid = Json.getStr(o, "uid");
                    if (targetUid == null) continue;
                    Map<String, Object> req = getJson(db("/friend_requests/" + enc(targetUid) + "/" + enc(myUid)), token);
                    if (req == null) continue;
                    String st = Json.getStr(req, "status");
                    if ("accepted".equals(st)) {
                        // add target to my friends
                        Map<String, Object> prof = getJson(db("/public_profiles/" + enc(targetUid)), token);
                        String name = prof == null ? Json.getStr(o, "name") : Json.getStr(prof, "nick");
                        if (name == null || name.isBlank()) name = prof == null ? null : Json.getStr(prof, "name");
                        if (name == null || name.isBlank()) name = Json.getStr(o, "name");
                        Map<String, Object> friend = new HashMap<>();
                        friend.put("uid", targetUid);
                        friend.put("name", name);
                        friend.put("nick", name);
                        friend.put("code", prof == null ? Json.getStr(o, "code") : Json.getStr(prof, "code"));
                        friend.put("publicKey", prof == null ? null : Json.getStr(prof, "publicKey"));
                        friend.put("addedAt", System.currentTimeMillis());
                        putJson(db("/users/" + enc(myUid) + "/friends/" + enc(targetUid)), friend, token);
                        delete(db("/users/" + enc(myUid) + "/outgoing_requests/" + enc(targetUid)), token);
                        delete(db("/friend_requests/" + enc(targetUid) + "/" + enc(myUid)), token);
                        changed = true;
                    } else if ("declined".equals(st)) {
                        delete(db("/users/" + enc(myUid) + "/outgoing_requests/" + enc(targetUid)), token);
                        delete(db("/friend_requests/" + enc(targetUid) + "/" + enc(myUid)), token);
                        changed = true;
                    }
                }
                if (changed) SwingUtilities.invokeLater(this::refreshFriendsAsync);
            } catch (Exception ignored) {}
        }, "selfmc-outgoing-requests").start();
    }

    private void removeSelectedFriend() {
        FriendItem f = friendsList.getSelectedValue();
        if (f == null || !auth.isLoggedIn()) return;
        final String friendUid = f.uid;
        final String name = f.name == null ? f.uid : f.name;
        int ok = JOptionPane.showConfirmDialog(this, I18n.getLocale().get("messenger.remove_confirm", name),
                I18n.getLocale().get("messenger.remove_friend"), JOptionPane.YES_NO_OPTION);
        if (ok != JOptionPane.YES_OPTION) return;
        new Thread(() -> {
            try {
                // Primary removal via CloudSyncService (removes own record; best-effort cleanup inside)
                cloud.removeFriend(friendUid);
                // Also best-effort cleanup of mirrored request leftovers
                try {
                    String myUid = auth.getSession().uid;
                    String token = auth.getValidIdToken();
                    delete(db("/friend_requests/" + enc(friendUid) + "/" + enc(myUid)), token);
                    delete(db("/friend_requests/" + enc(myUid) + "/" + enc(friendUid)), token);
                } catch (Exception ignored) {}

                SwingUtilities.invokeLater(() -> {
                    // Immediate UI update
                    for (int i = friendsModel.size() - 1; i >= 0; i--) {
                        FriendItem it = friendsModel.get(i);
                        if (it != null && friendUid.equals(it.uid)) friendsModel.remove(i);
                    }
                    if (friendUid.equals(selectedFriendUid)) {
                        openChat(null); // resets selectedFriend/messages/header
                    }
                    chatStatus.setText(I18n.getLocale().get("messenger.friend_removed"));
                    // Force background sync
                    refreshFriendsAsync();
                    refreshRequestsAsync();
                });
            } catch (Exception ex) {
                SwingUtilities.invokeLater(() -> JOptionPane.showMessageDialog(this, safeMsg(ex), I18n.getLocale().get("cloud.error_title"), JOptionPane.WARNING_MESSAGE));
            }
        }, "selfmc-remove-friend").start();
    }

    private void openChat(FriendItem f) {
        if (f == null) {
            selectedFriendUid = null; selectedFriendName = null; selectedFriendPubKey = null;
            chatTitle.setText(I18n.getLocale().get("messenger.no_chat"));
            chatStatus.setText(" ");
            removeFriendBtn.setVisible(false);
            clearHistoryMeBtn.setVisible(false);
            clearHistoryBothBtn.setVisible(false);
            inputField.setText("");
            inputField.setEnabled(false); sendBtn.setEnabled(false);
            seenMsgIds.clear();
            messagesPanel.removeAll(); messagesPanel.revalidate(); messagesPanel.repaint();
            friendsList.clearSelection();
            return;
        }
        selectedFriendUid = f.uid;
        selectedFriendName = f.name == null ? f.uid : f.name;
        selectedFriendPubKey = f.pubKey;
        chatTitle.setText(selectedFriendName);
        removeFriendBtn.setVisible(true);
        boolean accepted = "accepted".equals(f.status);
        clearHistoryMeBtn.setVisible(accepted);
        clearHistoryBothBtn.setVisible(accepted);
        clearHistoryBothBtn.setText(I18n.getLocale().get("messenger.clear_for_both_short_name", selectedFriendName == null ? "" : selectedFriendName));
        boolean canChat = "accepted".equals(f.status);
        inputField.setEnabled(canChat);
        sendBtn.setEnabled(canChat);
        if (!canChat) {
            chatStatus.setText(I18n.getLocale().get("messenger.pending_cannot_chat"));
            seenMsgIds.clear();
            messagesPanel.removeAll(); messagesPanel.revalidate(); messagesPanel.repaint();
            return;
        }
        chatStatus.setText(I18n.getLocale().get("messenger.loading_chat"));
        seenMsgIds.clear();
        messagesPanel.removeAll(); messagesPanel.revalidate(); messagesPanel.repaint();
        loadMessagesAsync(true);
        new Thread(() -> {
            try {
                String token = auth.getValidIdToken();
                Map<String, Object> prof = getJson(db("/public_profiles/" + enc(f.uid)), token);
                if (prof != null) { String pk = Json.getStr(prof, "publicKey"); if (pk != null && !pk.isBlank()) selectedFriendPubKey = pk; }
            } catch (Exception ignored) {}
        }, "selfmc-peer-key").start();
    }

    private void sendMessage() {
        String text = inputField.getText();
        if (text == null) return; text = text.trim();
        if (text.isEmpty() || selectedFriendUid == null) return;
        if (text.length() > 500) { JOptionPane.showMessageDialog(this, I18n.getLocale().get("messenger.too_long"), I18n.getLocale().get("cloud.error_title"), JOptionPane.WARNING_MESSAGE); return; }
        // ensure friend is accepted
        FriendItem sel = friendsList.getSelectedValue();
        if (sel == null || !"accepted".equals(sel.status)) { JOptionPane.showMessageDialog(this, I18n.getLocale().get("messenger.pending_cannot_chat"), I18n.getLocale().get("cloud.error_title"), JOptionPane.WARNING_MESSAGE); return; }
        long now = System.currentTimeMillis();
        if (now - lastSendMs < 1000) { chatStatus.setText(I18n.getLocale().get("messenger.slow_down")); return; }
        if (!auth.isLoggedIn() || !CloudConfig.isConfigured()) return;

        final String msgText = text;
        sendBtn.setEnabled(false);
        new Thread(() -> {
            try {
                String myUid = auth.getSession().uid;
                String token = auth.getValidIdToken();
                String peerPub = selectedFriendPubKey;
                if (peerPub == null || peerPub.isBlank()) {
                    Map<String, Object> prof = getJson(db("/public_profiles/" + enc(selectedFriendUid)), token);
                    peerPub = prof == null ? null : Json.getStr(prof, "publicKey");
                    selectedFriendPubKey = peerPub;
                }
                if (peerPub == null || peerPub.isBlank()) throw new RuntimeException(I18n.getLocale().get("messenger.no_peer_key"));
                E2E.KeyPairBundle my = E2E.loadOrCreate(myUid);
                String payload = E2E.encrypt(myUid, my.privateB64, peerPub, msgText);
                String chatId = chatId(myUid, selectedFriendUid);
                String msgId = Long.toString(System.currentTimeMillis(), 36) + "-" + Integer.toString(new Random().nextInt(0xffff), 36);
                Map<String, Object> msg = new HashMap<>();
                msg.put("from", myUid); msg.put("to", selectedFriendUid); msg.put("ts", System.currentTimeMillis());
                msg.put("payload", payload); msg.put("type", "e2e-aesgcm-v1");
                putJson(db("/chats/" + enc(chatId) + "/messages/" + enc(msgId)), msg, token);
                lastSendMs = System.currentTimeMillis();
                SwingUtilities.invokeLater(() -> { inputField.setText(""); sendBtn.setEnabled(true); chatStatus.setText(I18n.getLocale().get("messenger.sent")); });
                loadMessagesAsync(false);
            } catch (Exception ex) {
                SwingUtilities.invokeLater(() -> { sendBtn.setEnabled(true); chatStatus.setText(I18n.getLocale().get("messenger.error", safeMsg(ex))); });
            }
        }, "selfmc-send-msg").start();
    }

    private void loadMessagesAsync(boolean scrollBottom) {
        if (!auth.isLoggedIn() || !CloudConfig.isConfigured()) return;
        String peerUid = selectedFriendUid;
        if (peerUid == null) return;
        if (!polling.compareAndSet(false, true) && !scrollBottom) return;
        new Thread(() -> {
            try {
                String myUid = auth.getSession().uid;
                String token = auth.getValidIdToken();
                String chat = chatId(myUid, peerUid);
                Map<String, Object> map = getJson(db("/chats/" + enc(chat) + "/messages"), token);
                List<Map<String, Object>> msgs = new ArrayList<>();
                if (map != null) {
                    for (Map.Entry<String, Object> e : map.entrySet()) {
                        Map<String, Object> m = Json.obj(e.getValue()); if (m == null) continue;
                        m.put("_id", e.getKey()); msgs.add(m);
                    }
                }
                msgs.sort(Comparator.comparingLong(m -> Json.numLong(m.get("ts"), 0L)));
                if (msgs.size() > 100) msgs = msgs.subList(msgs.size() - 100, msgs.size());

                E2E.KeyPairBundle my = E2E.loadOrCreate(myUid);
                String peerPub = selectedFriendPubKey;
                if (peerPub == null || peerPub.isBlank()) {
                    Map<String, Object> prof = getJson(db("/public_profiles/" + enc(peerUid)), token);
                    peerPub = prof == null ? null : Json.getStr(prof, "publicKey");
                    selectedFriendPubKey = peerPub;
                }
                long clearedAt = getClearedAt(myUid, peerUid);
                try {
                    Map<String, Object> clr = getJson(db("/chat_clears/" + enc(chat)), token);
                    if (clr != null) {
                        long remote = Json.numLong(clr.get("clearedAt"), 0L);
                        if (remote > clearedAt) clearedAt = remote;
                    }
                } catch (Exception ignored) {}
                final long effectiveClearedAt = clearedAt;
                final String peerPubFinal = peerPub;
                final List<RenderedMsg> rendered = new ArrayList<>();
                for (Map<String, Object> m : msgs) {
                    String id = Json.getStr(m, "_id"); if (id == null) continue;
                    String from = Json.getStr(m, "from"); long ts = Json.numLong(m.get("ts"), 0L);
                    if (ts <= effectiveClearedAt) continue;
                    String payload = Json.getStr(m, "payload");
                    String text;
                    if (payload == null) text = "";
                    else if (peerPubFinal == null || peerPubFinal.isBlank()) text = I18n.getLocale().get("messenger.encrypted_waiting_key");
                    else { try { text = E2E.decrypt(myUid, my.privateB64, peerPubFinal, payload); } catch (Exception ex) { text = I18n.getLocale().get("messenger.decrypt_failed"); } }
                    if (text.length() > 500) text = text.substring(0, 500);
                    rendered.add(new RenderedMsg(id, from, ts, text));
                }
                SwingUtilities.invokeLater(() -> {
                    if (!peerUid.equals(selectedFriendUid)) return;
                    boolean added = false;
                    for (RenderedMsg rm : rendered) { if (seenMsgIds.contains(rm.id)) continue; seenMsgIds.add(rm.id); appendMessageBubble(rm); added = true; }
                    if (added || scrollBottom) scrollMessagesToBottom();
                    chatStatus.setText(I18n.getLocale().get("messenger.e2ee_ready"));
                });
            } catch (Exception ex) {
                SwingUtilities.invokeLater(() -> { if (peerUid.equals(selectedFriendUid)) chatStatus.setText(I18n.getLocale().get("messenger.error", safeMsg(ex))); });
            } finally { polling.set(false); }
        }, "selfmc-load-msgs").start();
    }

    private static class RenderedMsg { final String id, from, text; final long ts; RenderedMsg(String id,String from,long ts,String text){this.id=id;this.from=from;this.ts=ts;this.text=text;} }

    private void appendMessageBubble(RenderedMsg rm) {
        boolean mine = auth.getSession() != null && rm.from != null && rm.from.equals(auth.getSession().uid);
        JPanel row = new JPanel(new BorderLayout()); row.setOpaque(false); row.setBorder(new EmptyBorder(4,4,4,4));
        JTextArea area = new JTextArea(rm.text); area.setEditable(false); area.setLineWrap(true); area.setWrapStyleWord(true);
        area.setOpaque(false); area.setBorder(null); area.setFont(Theme.font(13f)); area.setForeground(Theme.TEXT);
        String time = new java.text.SimpleDateFormat("HH:mm").format(new java.util.Date(rm.ts));
        JLabel meta = Theme.label((mine ? I18n.getLocale().get("messenger.me") : (selectedFriendName == null ? "" : selectedFriendName)) + " • " + time, 10f, Theme.MUTED);
        JPanel bubble = new JPanel(); bubble.setOpaque(true); bubble.setBackground(mine ? new Color(80, 100, 170) : Theme.CARD);
        bubble.setBorder(new EmptyBorder(8,10,8,10)); bubble.setLayout(new BoxLayout(bubble, BoxLayout.Y_AXIS));
        meta.setAlignmentX(Component.LEFT_ALIGNMENT); area.setAlignmentX(Component.LEFT_ALIGNMENT);
        bubble.add(meta); bubble.add(Box.createVerticalStrut(4)); bubble.add(area);
        bubble.setMaximumSize(new Dimension(520, Integer.MAX_VALUE));
        JPanel align = new JPanel(new FlowLayout(mine ? FlowLayout.RIGHT : FlowLayout.LEFT, 0, 0)); align.setOpaque(false); align.add(bubble);
        row.add(align, BorderLayout.CENTER);
        messagesPanel.add(row); messagesPanel.revalidate(); messagesPanel.repaint();
    }

    private void scrollMessagesToBottom() { SwingUtilities.invokeLater(() -> { JScrollBar bar = messagesScroll.getVerticalScrollBar(); bar.setValue(bar.getMaximum()); }); }
    private void startPolling() { stopPolling(); pollTimer = new javax.swing.Timer(3000, e -> { loadMessagesAsync(false); refreshRequestsAsync(); processOutgoingAcceptedAsync(); }); pollTimer.setRepeats(true); pollTimer.start(); }
    private void stopPolling() { if (pollTimer != null) { pollTimer.stop(); pollTimer = null; } }

    private java.nio.file.Path chatClearedPath() {
        return selfmc.util.OsUtil.getAppDir().resolve("chat-cleared.json");
    }

    private synchronized Map<String, Object> loadClearedMap() {
        try {
            java.nio.file.Path p = chatClearedPath();
            if (!java.nio.file.Files.exists(p)) return new HashMap<>();
            Object root = Json.parse(selfmc.util.FileUtil.readString(p));
            Map<String, Object> m = Json.obj(root);
            return m == null ? new HashMap<>() : new HashMap<>(m);
        } catch (Exception e) {
            return new HashMap<>();
        }
    }

    private synchronized void saveClearedMap(Map<String, Object> m) {
        try {
            selfmc.util.FileUtil.writeString(chatClearedPath(), Json.stringifyPretty(m));
        } catch (Exception ignored) {}
    }

    private long getClearedAt(String myUid, String friendUid) {
        Map<String, Object> m = loadClearedMap();
        Object v = m.get(myUid + "|" + friendUid);
        return Json.numLong(v, 0L);
    }

    private void setClearedAt(String myUid, String friendUid, long ts) {
        Map<String, Object> m = loadClearedMap();
        m.put(myUid + "|" + friendUid, ts);
        saveClearedMap(m);
    }

    private void clearHistoryForSelected(boolean forBoth) {
        if (selectedFriendUid == null || !auth.isLoggedIn()) return;
        final String friendUid = selectedFriendUid;
        final String name = selectedFriendName == null ? selectedFriendUid : selectedFriendName;
        String confirm = forBoth ? I18n.getLocale().get("messenger.clear_for_both_confirm", name) : I18n.getLocale().get("messenger.clear_for_me_confirm");
        int ok = JOptionPane.showConfirmDialog(this, confirm, I18n.getLocale().get("messenger.clear_history_title"), JOptionPane.YES_NO_OPTION);
        if (ok != JOptionPane.YES_OPTION) return;

        final long clearTs = Long.MAX_VALUE; // hide absolutely all history
        final String myUid = auth.getSession().uid;
        // Always clear locally immediately
        setClearedAt(myUid, friendUid, clearTs);
        seenMsgIds.clear();
        messagesPanel.removeAll();
        messagesPanel.revalidate(); messagesPanel.repaint();
        chatStatus.setText(I18n.getLocale().get("messenger.history_cleared"));

        if (forBoth) {
            // Also set shared clear marker so both sides hide history
            new Thread(() -> {
                try {
                    String token = auth.getValidIdToken();
                    Map<String, Object> payload = new HashMap<>();
                    payload.put("clearedAt", System.currentTimeMillis());
                    payload.put("by", myUid);
                    payload.put("ts", System.currentTimeMillis());
                    putJson(db("/chat_clears/" + enc(chatId(myUid, friendUid))), payload, token);
                } catch (Exception e) {
                    SwingUtilities.invokeLater(() -> chatStatus.setText(I18n.getLocale().get("messenger.error", safeMsg(e))));
                }
            }, "selfmc-clear-chat-both").start();
        }
        // background reload (will be filtered)
        loadMessagesAsync(true);
    }

    private String chatId(String a, String b) { return (a.compareTo(b) <= 0) ? (a + "_" + b) : (b + "_" + a); }
    private String db(String p) { String base = CloudConfig.firebaseDbUrl(); if (base == null) throw new IllegalStateException("FIREBASE_DB_URL is not configured"); return base + p + ".json"; }
    private String enc(String s) { return URLEncoder.encode(s == null ? "" : s, StandardCharsets.UTF_8).replace("+", "%20"); }
    private String authParam(String url, String token) { return (url.contains("?") ? "&" : "?") + "auth=" + URLEncoder.encode(token, StandardCharsets.UTF_8); }

    private Map<String, Object> getJson(String url, String token) throws Exception { Object r = getRaw(url, token); return Json.obj(r); }
    private Object getRaw(String url, String token) throws Exception {
        HttpRequest req = HttpRequest.newBuilder(URI.create(url + authParam(url, token))).GET().header("Accept", "application/json").build();
        HttpResponse<String> resp = http.send(req, HttpResponse.BodyHandlers.ofString());
        if (resp.statusCode() >= 400) throw new RuntimeException("HTTP " + resp.statusCode() + ": " + resp.body());
        String b = resp.body(); if (b == null || b.isBlank() || "null".equals(b.trim())) return null; return Json.parse(b);
    }
    private void putJson(String url, Object value, String token) throws Exception {
        String json = (value instanceof String s) ? Json.stringify(s) : Json.stringify((Map<?,?>) value);
        HttpRequest req = HttpRequest.newBuilder(URI.create(url + authParam(url, token))).header("Content-Type", "application/json").PUT(HttpRequest.BodyPublishers.ofString(json)).build();
        HttpResponse<String> resp = http.send(req, HttpResponse.BodyHandlers.ofString());
        if (resp.statusCode() >= 400) throw new RuntimeException("HTTP " + resp.statusCode() + ": " + resp.body());
    }
    private void patchJson(String url, Map<String, Object> value, String token) throws Exception {
        String json = Json.stringify(value);
        HttpRequest req = HttpRequest.newBuilder(URI.create(url + authParam(url, token))).header("Content-Type", "application/json").method("PATCH", HttpRequest.BodyPublishers.ofString(json)).build();
        HttpResponse<String> resp = http.send(req, HttpResponse.BodyHandlers.ofString());
        if (resp.statusCode() >= 400) throw new RuntimeException("HTTP " + resp.statusCode() + ": " + resp.body());
    }
    private void delete(String url, String token) throws Exception {
        HttpRequest req = HttpRequest.newBuilder(URI.create(url + authParam(url, token))).DELETE().build();
        HttpResponse<String> resp = http.send(req, HttpResponse.BodyHandlers.ofString());
        // Best-effort: ignore not found / permission denied for cleanup.
        if (resp.statusCode() >= 400 && resp.statusCode() != 404 && resp.statusCode() != 401 && resp.statusCode() != 403) {
            throw new RuntimeException("HTTP " + resp.statusCode() + ": " + resp.body());
        }
    }

    private String safeMsg(Exception e) { String m = e.getMessage(); if (m == null || m.isBlank()) return e.getClass().getSimpleName(); return m.length() > 300 ? m.substring(0,300)+"..." : m; }
    private static Map<String,Object> mapOf(Object... kv) { Map<String,Object> m=new HashMap<>(); for(int i=0;i+1<kv.length;i+=2) m.put(String.valueOf(kv[i]), kv[i+1]); return m; }
}
