const E = encodeURIComponent;
function postCard(p) {
  const thread = h('div', {});
  const loadComments = async () => {
    const rows = await api('social', 'GET', `/api/v1/posts/${p.id}/comments`);
    thread.replaceChildren(...rows.map(c => h('div', {class: 'bubble'}, c.text)),
      form('Add a comment', [{name: 'text', label: 'Comment'}], 'Comment', async v => { await api('social', 'POST', `/api/v1/posts/${p.id}/comments`, v); await loadComments(); }));
  };
  return h('div', {class: 'card'},
    h('span', {class: 'pill'}, p.kind), h('p', {class: 'text'}, p.text), h('div', {class: 'muted'}, `by ${p.authorId}  |  ${new Date(p.createdAt).toLocaleString()}`),
    h('div', {class: 'row'},
      btn(`${p.liked ? 'Unlike' : 'Like'} (${p.likes})`, async () => { await api('social', p.liked ? 'DELETE' : 'PUT', `/api/v1/posts/${p.id}/like`); refresh(); }),
      btn(`Comments (${p.comments})`, loadComments, 'alt'),
      p.authorId === store.user.id
        ? btn('Delete', async () => { await api('social', 'DELETE', `/api/v1/posts/${p.id}`); refresh(); }, 'red')
        : btn('Follow author', async () => { await api('social', 'PUT', `/api/v1/follows/${p.authorId}`); toast('Following'); }, 'alt')),
    thread);
}
let page = 0;
boot('social', [
  {title: 'Feed', sub: 'Posts from the community.', render: async () => {
    const rows = await api('social', 'GET', `/api/v1/feed?page=${page}`);
    return [form('New post', [{name: 'text', label: 'What are you working on?', type: 'textarea'}, {name: 'kind', label: 'Kind', options: ['UPDATE', 'IDEA', 'MILESTONE', 'THANK_YOU']}], 'Publish',
        async v => { await api('social', 'POST', '/api/v1/posts', v); refresh(); }),
      ...(rows.length ? rows.map(postCard) : [empty('No posts on this page.')]),
      h('div', {class: 'row'}, page > 0 ? btn('Newer', () => { page--; refresh(); }, 'alt') : null, rows.length === 20 ? btn('Older', () => { page++; refresh(); }, 'alt') : null)];
  }},
  {title: 'My public profile', sub: 'What other people see.', render: async () => {
    const r = await api('social', 'GET', `/api/v1/profiles/${store.user.id}`), p = r.profile;
    return [h('div', {class: 'balance'}, h('b', {}, store.user.name), `${r.followers} followers  |  ${r.following} following`),
      form('Edit', [{name: 'headline', label: 'Headline', value: p.headline}, {name: 'location', label: 'Location', value: p.location}, {name: 'avatarUrl', label: 'Avatar link', value: p.avatarUrl},
        {name: 'skills', label: 'Skills, separated by commas', value: (p.skills || []).join(', ')}, {name: 'bio', label: 'About you', type: 'textarea', value: p.bio}], 'Save',
        async v => { await api('social', 'PUT', '/api/v1/profiles/me', {...v, skills: list(v.skills)}); toast('Saved'); })];
  }},
  {title: 'People', sub: 'Look someone up by user ID, follow them, read or leave reviews.', render: () => {
    const out = h('div', {});
    const open = async id => {
      const [r, reviews] = await Promise.all([api('social', 'GET', `/api/v1/profiles/${E(id)}`), api('social', 'GET', `/api/v1/reviews/${E(id)}`)]);
      out.replaceChildren(h('div', {class: 'card'}, h('h3', {}, r.profile.headline || id), h('p', {class: 'text'}, r.profile.bio || ''), h('p', {class: 'muted'}, `${r.followers} followers  |  ${r.following} following`),
        h('div', {class: 'row'}, btn('Follow', async () => { await api('social', 'PUT', `/api/v1/follows/${E(id)}`); open(id); }), btn('Unfollow', async () => { await api('social', 'DELETE', `/api/v1/follows/${E(id)}`); open(id); }, 'alt'))),
        ...reviews.map(x => h('div', {class: 'card'}, h('b', {}, `${x.stars} / 5`), h('p', {class: 'text'}, x.text || ''))),
        form('Leave a review', [{name: 'stars', label: 'Stars', options: ['5', '4', '3', '2', '1']}, {name: 'text', label: 'Review', type: 'textarea'}], 'Post review',
          async v => { await api('social', 'POST', `/api/v1/reviews/${E(id)}`, {stars: Number(v.stars), text: v.text}); open(id); }));
    };
    return [form('Find a person', [{name: 'id', label: 'User ID'}], 'Open', v => open(v.id.trim())), out];
  }},
  {title: 'Report', sub: 'Flag a post, comment or person for the moderators.', render: () =>
    form('New report', [{name: 'targetType', label: 'What', options: ['POST', 'COMMENT', 'USER']}, {name: 'targetId', label: 'ID'}, {name: 'reason', label: 'Reason', type: 'textarea'}], 'Send report',
      async v => { await api('social', 'POST', '/api/v1/reports', v); toast('Report sent'); })},
  {title: 'Reports', admin: true, roles: ['MODERATOR'], sub: 'Newest first.', render: async () => {
    const rows = await api('social', 'GET', '/api/v1/admin/reports');
    return rows.length ? rows.map(r => h('div', {class: 'card'}, h('span', {class: 'pill'}, r.targetType), h('p', {class: 'text'}, r.reason), h('div', {class: 'muted'}, `target ${r.targetId}  |  from ${r.reporterId}`))) : empty('No reports.');
  }},
  {title: 'Storage', admin: true, sub: 'Where this service keeps its files. A folder on this machine, or a NAS that is mounted on it.', render: () => storagePanel('social', '/api/v1/admin/storage-settings')},
]);
