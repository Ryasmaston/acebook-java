
(() => {
    function setPanel(id, open) {
        const panel = document.getElementById(id);
        if (!panel) return null;
        panel.hidden = !open;
        document.querySelectorAll(`[data-collapse-target="${id}"]`)
            .forEach(b => b.setAttribute('aria-expanded', String(open)));
        return panel;
    }

    document.addEventListener('click', (event) => {
        const toggle = event.target.closest('[data-collapse-target], [data-comments-toggle]');
        if (toggle) {
            const id = toggle.dataset.collapseTarget || toggle.dataset.commentsToggle;
            const panel = document.getElementById(id);
            const opening = panel && panel.hidden;
            setPanel(id, opening);
            if (opening && toggle.dataset.collapseTarget) {
                panel.querySelector('form[id^="comment-form-"] input[name="content"]')?.focus({ preventScroll: true });
            }
        }

        document.querySelectorAll('details[data-dropdown][open]').forEach(d => {
            if (!d.contains(event.target)) d.open = false;
        });
    });

    document.addEventListener('keydown', (event) => {
        if (event.key !== 'Escape') return;
        document.querySelectorAll('details[data-dropdown][open]').forEach(d => {
            d.open = false;
            d.querySelector('summary')?.focus();
        });
    });

    document.addEventListener('htmx:afterSettle', () => {
        document.querySelectorAll('[data-comment-count]').forEach(el => {
            const list = document.getElementById('comments-list-' + el.dataset.commentCount);
            if (!list) return;
            const n = list.querySelectorAll('[data-comment]').length;
            el.textContent = n + (n === 1 ? ' comment' : ' comments');
            el.hidden = n === 0;
        });
    });

    const composer = document.getElementById('new-post-content');
    if (composer) {
        const grow = () => {
            composer.style.height = 'auto';
            composer.style.height = composer.scrollHeight + 'px';
        };
        composer.addEventListener('input', () => {
            grow();
            composer.setCustomValidity(composer.value && !composer.value.trim() ? 'Write something before posting' : '');
        });
        composer.addEventListener('keydown', (event) => {
            if (event.key === 'Enter' && (event.ctrlKey || event.metaKey)) {
                event.preventDefault();
                composer.form.requestSubmit();
            }
        });
    }
})();
