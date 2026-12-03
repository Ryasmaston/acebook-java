(() => {
    const button = document.getElementById('nav-messages-button');
    if (!button) return;

    const badge = document.getElementById('nav-messages-badge');
    const menu = document.getElementById('nav-messages-menu');
    const list = document.getElementById('nav-messages-list');
    const popup = document.getElementById('chat-popup');
    const popupAvatar = document.getElementById('chat-popup-avatar');
    const popupName = document.getElementById('chat-popup-name');
    const popupStatus = document.getElementById('chat-popup-status');
    const popupProfile = document.getElementById('chat-popup-profile');
    const popupClose = document.getElementById('chat-popup-close');
    const popupScroller = document.getElementById('chat-popup-messages');
    const popupList = document.getElementById('chat-popup-list');
    const popupForm = document.getElementById('chat-popup-form');
    const popupInput = document.getElementById('chat-popup-input');
    const popupError = document.getElementById('chat-popup-error');

    const PLACEHOLDER = 'https://upload.wikimedia.org/wikipedia/commons/8/89/Portrait_Placeholder.png';
    const reduceMotion = window.matchMedia('(prefers-reduced-motion: reduce)');
    const QUICK_REACTIONS = ['👍', '❤️', '😂', '😮', '😢', '😡'];
    const PICKER_URL = 'https://cdn.jsdelivr.net/npm/emoji-picker-element@1.27.0/index.js';

    let friends = [];
    let friendsLoaded = false;
    let friendsFailed = false;
    const unread = new Map();
    let open = null;
    let socket;
    let reconnectDelay = 1000;
    let isTyping = false;
    let typingTimeout;
    let remoteTypingTimeout;
    let reactingTo = null;
    let pickerOverlay = null;

    async function api(url, options = {}) {
        const response = await fetch(url, options);
        if (!response.ok) throw new Error(await response.text() || `Request failed: ${response.status}`);
        return response.status === 204 ? null : response.json();
    }

    function el(tag, className, text) {
        const node = document.createElement(tag);
        if (className) node.className = className;
        if (text !== undefined) node.textContent = text;
        return node;
    }

    function nameOf(friend) {
        return friend.username || 'Friend';
    }

    function isFriend(id) {
        return friends.some(f => f.id === id);
    }

    function animate(node, keyframes, duration) {
        if (!reduceMotion.matches && node.animate) node.animate(keyframes, { duration, easing: 'ease-out' });
    }

    function pickerTheme() {
        return document.documentElement.classList.contains('dark') ? 'dark' : 'light';
    }


    function renderBadge(pulse = false) {
        const total = [...unread.values()].reduce((sum, n) => sum + n, 0);
        badge.hidden = total === 0;
        badge.textContent = total > 9 ? '9+' : String(total);
        button.setAttribute('aria-label', total ? `Messages, ${total} unread` : 'Messages');
        if (pulse && total) {
            animate(badge, [{ transform: 'scale(1)' }, { transform: 'scale(1.4)' }, { transform: 'scale(1)' }], 400);
        }
    }


    function renderMenu() {
        if (!friendsLoaded) return;
        if (friendsFailed) {
            list.replaceChildren(el('li', 'px-4 py-3 text-slate-500 dark:text-slate-400',
                'Couldn’t load your friends. Refresh the page to try again.'));
            return;
        }
        if (friends.length === 0) {
            const item = el('li', 'px-4 py-3 text-slate-500 dark:text-slate-400', 'Add friends to start chatting. ');
            const link = el('a', 'font-medium text-indigo-700 hover:underline dark:text-indigo-400', 'Find friends');
            link.href = '/friends-page';
            item.appendChild(link);
            list.replaceChildren(item);
            return;
        }
        const sorted = [...friends].sort((a, b) =>
            (unread.get(b.id) || 0) - (unread.get(a.id) || 0) || nameOf(a).localeCompare(nameOf(b)));
        list.replaceChildren(...sorted.map(friend => {
            const count = unread.get(friend.id) || 0;
            const item = el('li');
            const row = el('button',
                'm-0 flex w-full cursor-pointer items-center gap-3 px-4 py-2 text-left hover:bg-slate-50 focus-visible:bg-slate-50 focus-visible:outline-none dark:hover:bg-slate-700 dark:focus-visible:bg-slate-700');
            row.type = 'button';
            row.id = `nav-chat-${friend.id}`;
            const avatar = el('img', 'h-9 w-9 shrink-0 rounded-full object-cover');
            avatar.src = friend.profilePictureUrl || PLACEHOLDER;
            avatar.alt = '';
            row.appendChild(avatar);
            row.appendChild(el('span',
                `min-w-0 flex-1 truncate ${count ? 'font-semibold text-slate-900 dark:text-white' : 'text-slate-700 dark:text-slate-200'}`, nameOf(friend)));
            if (count) {
                row.appendChild(el('span',
                    'shrink-0 rounded-full bg-pink-600 px-2 text-xs font-bold leading-5 text-white', String(count)));
                row.setAttribute('aria-label', `${nameOf(friend)}, ${count} unread`);
            }
            row.addEventListener('click', () => {
                closeMenu();
                openChat(friend);
            });
            item.appendChild(row);
            return item;
        }));
    }

    function openMenu() {
        renderMenu();
        menu.hidden = false;
        button.setAttribute('aria-expanded', 'true');
    }

    function closeMenu() {
        menu.hidden = true;
        button.setAttribute('aria-expanded', 'false');
    }

    button.addEventListener('click', () => (menu.hidden ? openMenu() : closeMenu()));

    document.addEventListener('click', event => {
        if (!menu.hidden && !menu.contains(event.target) && !button.contains(event.target)) closeMenu();
        if (reactingTo !== null && !event.target.closest?.('[data-reaction-control]')) closeQuickReactions();
    });

    document.addEventListener('keydown', event => {
        if (event.key !== 'Escape') return;
        if (pickerOverlay && !pickerOverlay.hidden) {
            closeFullPicker();
            popupInput.focus();
        } else if (reactingTo !== null) {
            const id = reactingTo;
            closeQuickReactions();
            document.getElementById(`chat-popup-react-${id}`)?.focus();
        } else if (!menu.hidden) {
            closeMenu();
            button.focus();
        } else if (!popup.hidden && popup.contains(document.activeElement)) {
            closeChat();
            button.focus();
        }
    });


    async function openChat(friend) {
        stopTyping();
        reactingTo = null;
        closeFullPicker();
        const wasHidden = popup.hidden;
        open = { friend, messages: new Map() };
        popupAvatar.src = friend.profilePictureUrl || PLACEHOLDER;
        popupName.textContent = nameOf(friend);
        popupStatus.textContent = '';
        popupProfile.href = `/profile/${friend.id}`;
        popupError.textContent = '';
        popupInput.value = '';
        popupList.replaceChildren(el('li', 'py-6 text-center text-slate-500 dark:text-slate-400', 'Loading messages...'));
        popup.hidden = false;
        if (wasHidden) {
            animate(popup, [{ opacity: 0, transform: 'translateY(12px)' }, { opacity: 1, transform: 'none' }], 180);
        }
        popupInput.focus();

        try {
            const history = await api(`/messages/${friend.id}`);
            if (open?.friend.id !== friend.id) return;
            history.forEach(m => open.messages.set(m.id, m));
            renderMessages();
            markRead();
        } catch (error) {
            console.error('Could not load messages:', error);
            if (open?.friend.id !== friend.id) return;
            popupList.replaceChildren();
            popupError.textContent = 'Couldn’t load messages. Close the chat and try again.';
        }
    }

    function closeChat() {
        stopTyping();
        clearTimeout(remoteTypingTimeout);
        reactingTo = null;
        closeFullPicker();
        popup.hidden = true;
        open = null;
    }

    popupClose.addEventListener('click', closeChat);

    function renderMessages({ keepScroll = false } = {}) {
        if (!open) return;
        const nearBottom = popupScroller.scrollHeight - popupScroller.scrollTop - popupScroller.clientHeight < 40;
        const previousScroll = popupScroller.scrollTop;
        const friendId = open.friend.id;
        const sorted = [...open.messages.values()].sort((a, b) => a.id - b.id);

        if (sorted.length === 0) {
            popupList.replaceChildren(el('li', 'py-6 text-center text-slate-500 dark:text-slate-400',
                `No messages yet. Say hello to ${nameOf(open.friend)}.`));
            return;
        }

        const lastSeen = sorted.filter(m => m.senderId !== friendId && m.readAt).pop();
        popupList.replaceChildren(...sorted.map((message, index) => {
            const isMine = message.senderId !== friendId;
            const previous = sorted[index - 1];
            const item = el('li', `group flex flex-col ${isMine ? 'items-end' : 'items-start'}`);
            if (previous && previous.senderId !== message.senderId) item.classList.add('mt-2');

            item.appendChild(el('span', 'sr-only', isMine ? 'You:' : `${nameOf(open.friend)}:`));
            const bubble = el('p', isMine
                    ? 'whitespace-pre-wrap break-words rounded-2xl rounded-br-md bg-indigo-600 px-3 py-1.5 text-white'
                    : 'whitespace-pre-wrap break-words rounded-2xl rounded-bl-md bg-slate-100 px-3 py-1.5 text-slate-900 dark:bg-slate-700 dark:text-slate-100',
                message.content);
            if (message.sentAt) {
                bubble.title = new Date(message.sentAt).toLocaleString([], {
                    weekday: 'short', hour: '2-digit', minute: '2-digit'
                });
            }
            const line = el('div', `flex w-full items-center gap-1 ${isMine ? 'flex-row-reverse' : ''}`);
            const bubbleWrap = el('div', `flex min-w-0 max-w-[80%] flex-col ${isMine ? 'items-end' : 'items-start'}`);
            bubbleWrap.appendChild(bubble);
            const chips = renderReactionChips(message, isMine);
            if (chips) bubbleWrap.appendChild(chips);
            line.appendChild(bubbleWrap);
            const reactButton = el('button',
                `m-0 flex h-7 w-7 shrink-0 cursor-pointer items-center justify-center rounded-full text-base text-slate-500 hover:bg-slate-100 hover:text-slate-900 dark:text-slate-400 dark:hover:bg-slate-700 dark:hover:text-white focus-visible:opacity-100 focus-visible:outline-2 focus-visible:outline-indigo-500 group-hover:opacity-100 ${reactingTo === message.id ? 'opacity-100' : 'opacity-40'}`,
                '☺');
            reactButton.type = 'button';
            reactButton.id = `chat-popup-react-${message.id}`;
            reactButton.dataset.reactionControl = '';
            reactButton.setAttribute('aria-label', 'Add reaction');
            reactButton.setAttribute('aria-expanded', String(reactingTo === message.id));
            reactButton.addEventListener('click', () => toggleQuickReactions(message.id));
            line.appendChild(reactButton);
            item.appendChild(line);

            if (reactingTo === message.id) item.appendChild(renderQuickReactions(message.id));
            if (message === lastSeen) {
                item.appendChild(el('span', 'mt-0.5 text-[11px] text-slate-500 dark:text-slate-400', 'Seen'));
            }
            return item;
        }));
        popupScroller.scrollTop = keepScroll && !nearBottom ? previousScroll : popupScroller.scrollHeight;
    }

    function myReaction(message) {
        const friendId = open?.friend.id;
        return Object.entries(message?.reactions || {}).find(([userId]) => Number(userId) !== friendId)?.[1];
    }

    function renderReactionChips(message, isMine) {
        const entries = Object.values(message.reactions || {});
        if (entries.length === 0) return null;
        const mine = myReaction(message);
        const wrap = el('div', `relative z-[1] -mt-1 flex flex-wrap gap-0.5 self-stretch px-2 ${isMine ? 'justify-start' : 'justify-end'}`);
        [...new Set(entries)].forEach(emoji => {
            const count = entries.filter(e => e === emoji).length;
            const selected = emoji === mine;
            const chip = el('button',
                `m-0 cursor-pointer rounded-full px-1.5 text-xs leading-5 shadow-sm ring-1 ${selected
                    ? 'bg-indigo-50 font-semibold text-indigo-700 ring-indigo-300 dark:bg-indigo-900 dark:text-indigo-200 dark:ring-indigo-700'
                    : 'bg-white text-slate-600 ring-slate-200 hover:ring-slate-300 dark:bg-slate-700 dark:text-slate-200 dark:ring-slate-600 dark:hover:ring-slate-500'}`,
                count > 1 ? `${emoji} ${count}` : emoji);
            chip.type = 'button';
            chip.setAttribute('aria-pressed', String(selected));
            chip.setAttribute('aria-label', selected
                ? `Remove your ${emoji} reaction, ${count} total`
                : `React with ${emoji}, ${count} so far`);
            chip.addEventListener('click', () => toggleReaction(message.id, emoji));
            wrap.appendChild(chip);
        });
        return wrap;
    }

    function renderQuickReactions(messageId) {
        const mine = myReaction(open.messages.get(messageId));
        const bar = el('div', 'mt-1 flex items-center gap-0.5 rounded-full bg-white px-1 py-0.5 shadow-md ring-1 ring-slate-200 dark:bg-slate-700 dark:ring-slate-600');
        bar.setAttribute('role', 'group');
        bar.setAttribute('aria-label', 'Choose a reaction');
        bar.dataset.reactionControl = '';
        QUICK_REACTIONS.forEach(emoji => {
            const option = el('button',
                `m-0 flex h-8 w-8 cursor-pointer items-center justify-center rounded-full text-lg hover:bg-slate-100 dark:hover:bg-slate-600 focus-visible:outline-2 focus-visible:outline-indigo-500 ${emoji === mine ? 'bg-indigo-50 dark:bg-indigo-900' : ''}`,
                emoji);
            option.type = 'button';
            option.setAttribute('aria-label', emoji === mine ? `Remove ${emoji} reaction` : `React with ${emoji}`);
            option.addEventListener('click', () => {
                closeQuickReactions();
                toggleReaction(messageId, emoji);
            });
            bar.appendChild(option);
        });
        const more = el('button',
            'm-0 flex h-8 w-8 cursor-pointer items-center justify-center rounded-full text-base font-bold text-slate-500 hover:bg-slate-100 hover:text-slate-900 dark:text-slate-400 dark:hover:bg-slate-600 dark:hover:text-white focus-visible:outline-2 focus-visible:outline-indigo-500',
            '+');
        more.type = 'button';
        more.setAttribute('aria-label', 'More reactions');
        more.addEventListener('click', () => openFullPicker(messageId));
        bar.appendChild(more);
        return bar;
    }

    function toggleQuickReactions(messageId) {
        reactingTo = reactingTo === messageId ? null : messageId;
        renderMessages({ keepScroll: true });
        if (reactingTo !== null) {
            document.querySelector(`#chat-popup-react-${messageId}`)
                ?.closest('li')?.querySelector('[role="group"] button')?.focus();
        }
    }

    function closeQuickReactions() {
        if (reactingTo === null) return;
        reactingTo = null;
        renderMessages({ keepScroll: true });
    }

    async function openFullPicker(messageId) {
        closeQuickReactions();
        try {
            await import(PICKER_URL);
        } catch (error) {
            console.error('Could not load emoji picker:', error);
            popupError.textContent = 'Couldn’t load the emoji picker. Try one of the quick reactions.';
            return;
        }
        if (!open) return;
        if (!pickerOverlay) {
            pickerOverlay = el('div', 'absolute inset-0 z-10 flex items-center justify-center bg-slate-900/30 p-2');
            pickerOverlay.setAttribute('role', 'dialog');
            pickerOverlay.setAttribute('aria-label', 'Choose a reaction');
            const picker = document.createElement('emoji-picker');
            picker.className = pickerTheme();
            picker.style.cssText = 'width:100%;height:100%;';
            picker.addEventListener('emoji-click', event => {
                const id = Number(pickerOverlay.dataset.messageId);
                closeFullPicker();
                toggleReaction(id, event.detail.unicode);
            });
            pickerOverlay.addEventListener('click', event => {
                if (event.target === pickerOverlay) closeFullPicker();
            });
            pickerOverlay.appendChild(picker);
            popup.appendChild(pickerOverlay);
        }
        pickerOverlay.querySelector('emoji-picker').className = pickerTheme();
        pickerOverlay.dataset.messageId = String(messageId);
        pickerOverlay.hidden = false;
        pickerOverlay.querySelector('emoji-picker')?.focus();
    }

    function closeFullPicker() {
        if (pickerOverlay) pickerOverlay.hidden = true;
    }

    async function toggleReaction(messageId, emoji) {
        if (!open) return;
        const friendId = open.friend.id;
        const mine = myReaction(open.messages.get(messageId));
        try {
            const result = await api(`/messages/${friendId}/${messageId}/reaction`, mine === emoji
                ? { method: 'DELETE' }
                : {
                    method: 'PUT',
                    headers: { 'Content-Type': 'application/json' },
                    body: JSON.stringify({ emoji })
                });
            popupError.textContent = '';
            const message = open?.friend.id === friendId ? open.messages.get(messageId) : null;
            if (!message) return;
            message.reactions = result.reactions;
            renderMessages({ keepScroll: true });
        } catch (error) {
            console.error('Could not react:', error);
            popupError.textContent = 'Couldn’t save your reaction. Try again.';
        }
    }

    async function markRead() {
        if (!open || popup.hidden || document.visibilityState !== 'visible') return;
        const friendId = open.friend.id;
        const fresh = [...open.messages.values()].filter(m => m.senderId === friendId && !m.readAt);
        unread.set(friendId, 0);
        renderBadge();
        if (fresh.length === 0) return;
        fresh.forEach(m => (m.readAt = new Date().toISOString()));
        try {
            await api(`/messages/${friendId}/read`, {
                method: 'POST',
                headers: { 'Content-Type': 'application/json' },
                body: JSON.stringify({ upToId: Math.max(...fresh.map(m => m.id)) })
            });
        } catch (error) {
            console.error('Could not mark messages as read:', error);
            fresh.forEach(m => (m.readAt = null));
        }
    }

    document.addEventListener('visibilitychange', markRead);

    popupForm.addEventListener('submit', async event => {
        event.preventDefault();
        const content = popupInput.value.trim();
        if (!content || !open) return;
        const friendId = open.friend.id;
        stopTyping();
        try {
            const message = await api(`/messages/${friendId}`, {
                method: 'POST',
                headers: { 'Content-Type': 'application/json' },
                body: JSON.stringify({ content })
            });
            popupInput.value = '';
            popupError.textContent = '';
            if (open?.friend.id === friendId) {
                open.messages.set(message.id, message);
                renderMessages();
            }
        } catch (error) {
            console.error('Could not send message:', error);
            popupError.textContent = 'Message not sent. Check your connection and try again.';
        }
    });


    function sendSocket(payload) {
        if (socket && socket.readyState === WebSocket.OPEN) socket.send(JSON.stringify(payload));
    }

    function stopTyping() {
        clearTimeout(typingTimeout);
        if (!isTyping || !open) return;
        isTyping = false;
        sendSocket({ type: 'STOP_TYPING', recipientId: open.friend.id });
    }

    popupInput.addEventListener('input', () => {
        if (!open) return;
        if (!isTyping) {
            isTyping = true;
            sendSocket({ type: 'TYPING', recipientId: open.friend.id });
        }
        clearTimeout(typingTimeout);
        typingTimeout = setTimeout(stopTyping, 2000);
    });
    popupInput.addEventListener('blur', stopTyping);

    function setFriendTyping(typing) {
        popupStatus.textContent = typing && open ? `typing...` : '';
    }

    function handleEvent(data) {
        const openId = open?.friend.id;

        if (data.type === 'TYPING' || data.type === 'STOP_TYPING') {
            if (data.senderId !== openId) return;
            clearTimeout(remoteTypingTimeout);
            setFriendTyping(data.type === 'TYPING');
            if (data.type === 'TYPING') remoteTypingTimeout = setTimeout(() => setFriendTyping(false), 4000);
            return;
        }
        if (data.type === 'READ') {
            if (data.readerId !== openId) return;
            open.messages.forEach(m => {
                if (m.recipientId === openId && m.id <= data.upToId) m.readAt = data.readAt;
            });
            renderMessages();
            return;
        }
        if (data.type === 'REACTION') {
            const message = open?.messages.get(data.messageId);
            if (!message) return;
            message.reactions = data.reactions;
            renderMessages({ keepScroll: true });
            return;
        }
        if (data.id == null || data.content == null) return;

        if (openId && (data.senderId === openId || data.recipientId === openId)) {
            if (data.senderId === openId) {
                clearTimeout(remoteTypingTimeout);
                setFriendTyping(false);
            }
            open.messages.set(data.id, data);
            renderMessages();
        }

        const incoming = isFriend(data.senderId);
        if (!incoming) return;
        const seenNow = data.senderId === openId && document.visibilityState === 'visible';
        if (seenNow) {
            markRead();
        } else {
            unread.set(data.senderId, (unread.get(data.senderId) || 0) + 1);
            renderBadge(true);
            if (!menu.hidden) renderMenu();
        }
    }

    function connect() {
        const protocol = window.location.protocol === 'https:' ? 'wss:' : 'ws:';
        socket = new WebSocket(`${protocol}//${window.location.host}/ws/messages`);
        socket.onopen = () => {
            if (reconnectDelay > 1000) loadUnread();
            reconnectDelay = 1000;
        };
        socket.onmessage = event => {
            try {
                handleEvent(JSON.parse(event.data));
            } catch (error) {
                console.error('Could not handle chat event:', error);
            }
        };
        socket.onclose = () => {
            setTimeout(connect, reconnectDelay);
            reconnectDelay = Math.min(reconnectDelay * 2, 30000);
        };
    }

    async function loadUnread() {
        try {
            const counts = await api('/messages/unread');
            unread.clear();
            counts.forEach(({ friendId, count }) => {
                if (friendId !== open?.friend.id) unread.set(friendId, count);
            });
            renderBadge();
            if (!menu.hidden) renderMenu();
        } catch (error) {
            console.error('Could not load unread messages:', error);
        }
    }

    async function start() {
        try {
            friends = await api('/friends');
        } catch (error) {
            console.error('Could not load friends:', error);
            friendsFailed = true;
        }
        friendsLoaded = true;
        renderMenu();
        await loadUnread();
        connect();
    }

    document.addEventListener('click', event => {
        const trigger = event.target.closest?.('[data-open-chat]');
        if (!trigger) return;
        const id = Number(trigger.dataset.openChat);
        const friend = friends.find(f => f.id === id) || {
            id,
            username: trigger.dataset.chatName,
            profilePictureUrl: trigger.dataset.chatAvatar || null
        };
        closeMenu();
        openChat(friend);
    });

    document.addEventListener('friends:changed', async () => {
        try {
            friends = await api('/friends');
            friendsFailed = false;
            renderMenu();
        } catch (error) {
            console.error('Could not reload friends:', error);
        }
    });

    start();
})();
