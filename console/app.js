/* Generated from the controllers of this service: every endpoint, with its access rule and a sample request. */
const ENDPOINTS = [{"m":"DELETE","p":"/api/v1/admin/posts/{id}","g":"Admin posts","d":"","a":"MODERATOR or ADMIN","b":null,"q":[],"f":[]},{"m":"GET","p":"/api/v1/admin/reports","g":"Admin reports","d":"","a":"MODERATOR or ADMIN","b":null,"q":[],"f":[]},{"m":"DELETE","p":"/api/v1/admin/reports/{id}","g":"Admin reports","d":"","a":"MODERATOR or ADMIN","b":null,"q":[],"f":[]},{"m":"GET","p":"/api/v1/admin/storage-settings","g":"Admin storage settings","d":"","a":"ADMIN","b":null,"q":[],"f":[]},{"m":"DELETE","p":"/api/v1/admin/storage-settings/attachments","g":"Admin storage settings","d":"","a":"ADMIN","b":null,"q":[],"f":[]},{"m":"PUT","p":"/api/v1/admin/storage-settings/attachments","g":"Admin storage settings","d":"","a":"ADMIN","b":{},"q":[],"f":[]},{"m":"POST","p":"/api/v1/admin/storage-settings/attachments/check","g":"Admin storage settings","d":"Tries the settings without saving them.","a":"ADMIN","b":{},"q":[],"f":[]},{"m":"GET","p":"/api/v1/admin/storage-settings/browse","g":"Admin storage settings","d":"The folders inside path.","a":"ADMIN","b":null,"q":[["path",true,""]],"f":[]},{"m":"POST","p":"/api/v1/admin/storage-settings/folders","g":"Admin storage settings","d":"Makes a folder from the picker and returns it, ready to open.","a":"ADMIN","b":{},"q":[],"f":[]},{"m":"GET","p":"/api/v1/bookmarks","g":"Bookmarks","d":"The posts this person saved, the most recently saved first.","a":"signed in","b":null,"q":[["page",true,"0"]],"f":[]},{"m":"PUT","p":"/api/v1/comments/{id}","g":"Comments","d":"","a":"signed in","b":{"text":"Hello from Postman"},"q":[],"f":[]},{"m":"DELETE","p":"/api/v1/comments/{id}/like","g":"Comments","d":"","a":"signed in","b":null,"q":[],"f":[]},{"m":"PUT","p":"/api/v1/comments/{id}/like","g":"Comments","d":"","a":"signed in","b":null,"q":[],"f":[]},{"m":"GET","p":"/api/v1/comments/{id}/replies","g":"Comments","d":"Every reply in the thread that starts at this comment, oldest first.","a":"signed in","b":null,"q":[],"f":[]},{"m":"GET","p":"/api/v1/feed","g":"Feed","d":"Everyone's posts, or with scope=following only the posts of people you follow and your own.","a":"signed in","b":null,"q":[["page",true,"0"],["scope",true,"all"]],"f":[]},{"m":"GET","p":"/api/v1/follows/me/followers","g":"Follows","d":"","a":"signed in","b":null,"q":[],"f":[]},{"m":"GET","p":"/api/v1/follows/me/following","g":"Follows","d":"","a":"signed in","b":null,"q":[],"f":[]},{"m":"DELETE","p":"/api/v1/follows/{userId}","g":"Follows","d":"","a":"signed in","b":null,"q":[],"f":[]},{"m":"PUT","p":"/api/v1/follows/{userId}","g":"Follows","d":"","a":"signed in","b":null,"q":[],"f":[]},{"m":"GET","p":"/api/v1/follows/{userId}/status","g":"Follows","d":"","a":"signed in","b":null,"q":[],"f":[]},{"m":"GET","p":"/health","g":"Health","d":"","a":"public","b":null,"q":[],"f":[]},{"m":"POST","p":"/internal/profiles/pictures","g":"Internal","d":"Takes {\"ids\": [...]}.","a":"internal","b":{"ids":"{{idsId}}"},"q":[],"f":[]},{"m":"POST","p":"/api/v1/media","g":"Media","d":"","a":"signed in","b":null,"q":[],"f":["file"]},{"m":"GET","p":"/api/v1/media/{id}","g":"Media","d":"","a":"public","b":null,"q":[],"f":[]},{"m":"GET","p":"/api/v1/people/cards","g":"People","d":"The name, username, pictures, headline and follower count of up to 60 people, for lists the app already has ids for.","a":"signed in","b":null,"q":[["ids",false,""]],"f":[]},{"m":"GET","p":"/api/v1/people/suggested","g":"People","d":"People on Brightforth: everyone except you, the people closest to you first (same city, then region, then country).","a":"signed in","b":null,"q":[["limit",true,"12"],["offset",true,"0"]],"f":[]},{"m":"POST","p":"/api/v1/posts","g":"Posts","d":"A new post, a share of another post (repostOf with no words or pictures), or a share with words added (a quote).","a":"signed in","b":{"text":"Hello from Postman","media":["string"],"background":"string","repostOf":"string"},"q":[],"f":[]},{"m":"DELETE","p":"/api/v1/posts/{id}","g":"Posts","d":"","a":"signed in","b":null,"q":[],"f":[]},{"m":"GET","p":"/api/v1/posts/{id}","g":"Posts","d":"","a":"signed in","b":null,"q":[],"f":[]},{"m":"PUT","p":"/api/v1/posts/{id}","g":"Posts","d":"","a":"signed in","b":{"text":"Hello from Postman"},"q":[],"f":[]},{"m":"DELETE","p":"/api/v1/posts/{id}/bookmark","g":"Posts","d":"","a":"signed in","b":null,"q":[],"f":[]},{"m":"PUT","p":"/api/v1/posts/{id}/bookmark","g":"Posts","d":"","a":"signed in","b":null,"q":[],"f":[]},{"m":"GET","p":"/api/v1/posts/{id}/comments","g":"Posts","d":"The first comments on a post.","a":"signed in","b":null,"q":[["sort",true,"top"],["page",true,"0"]],"f":[]},{"m":"POST","p":"/api/v1/posts/{id}/comments","g":"Posts","d":"","a":"signed in","b":{"text":"Hello from Postman","parentId":"{{parentId}}","media":"string"},"q":[],"f":[]},{"m":"DELETE","p":"/api/v1/posts/{id}/comments/{commentId}","g":"Posts","d":"The person who wrote the comment, or the author of the post it is on, can remove it.","a":"signed in","b":null,"q":[],"f":[]},{"m":"DELETE","p":"/api/v1/posts/{id}/like","g":"Posts","d":"","a":"signed in","b":null,"q":[],"f":[]},{"m":"PUT","p":"/api/v1/posts/{id}/like","g":"Posts","d":"","a":"signed in","b":null,"q":[],"f":[]},{"m":"PUT","p":"/api/v1/posts/{id}/reaction/{type}","g":"Posts","d":"","a":"signed in","b":null,"q":[],"f":[]},{"m":"DELETE","p":"/api/v1/posts/{id}/repost","g":"Posts","d":"","a":"signed in","b":null,"q":[],"f":[]},{"m":"POST","p":"/api/v1/posts/{id}/repost","g":"Posts","d":"Shares a post as it is.","a":"signed in","b":null,"q":[],"f":[]},{"m":"GET","p":"/api/v1/privacy/export","g":"Privacy","d":"","a":"signed in","b":null,"q":[],"f":[]},{"m":"GET","p":"/api/v1/profiles/avatars","g":"Profiles","d":"The picture each of these people uses, for the ones who have set one.","a":"signed in","b":null,"q":[["ids",false,""]],"f":[]},{"m":"PUT","p":"/api/v1/profiles/me","g":"Profiles","d":"","a":"signed in","b":{"headline":"Example","bio":"Hello from Postman","location":"string","avatarUrl":"https://example.com","skills":["string"]},"q":[],"f":[]},{"m":"PUT","p":"/api/v1/profiles/me/cover","g":"Profiles","d":"Sets or clears the wide picture across the top of the caller's profile.","a":"signed in","b":{"coverUrl":"https://example.com"},"q":[],"f":[]},{"m":"GET","p":"/api/v1/profiles/{userId}","g":"Profiles","d":"","a":"signed in","b":null,"q":[],"f":[]},{"m":"POST","p":"/api/v1/reports","g":"Reports","d":"","a":"signed in","b":{"targetType":"string","targetId":"{{targetId}}","reason":"Hello from Postman"},"q":[],"f":[]},{"m":"GET","p":"/api/v1/reviews/{userId}","g":"Reviews","d":"","a":"signed in","b":null,"q":[],"f":[]},{"m":"POST","p":"/api/v1/reviews/{userId}","g":"Reviews","d":"","a":"signed in","b":{"stars":5,"text":"Clear and reliable to work with"},"q":[],"f":[]},{"m":"GET","p":"/api/v1/users/{userId}/posts","g":"Users","d":"","a":"signed in","b":null,"q":[["page",true,"0"]],"f":[]}];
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
  {title: 'Reviews', sub: 'Rate someone from one to five stars. You can review a person once, and change your review later.', render: () => {
    const out = h('div', {});
    const stars = n => '\u2605'.repeat(n) + '\u2606'.repeat(5 - n);
    const open = async id => {
      const rows = await api('social', 'GET', `/api/v1/reviews/${E(id)}`);
      const mine = rows.find(x => x.authorId === store.user.id);
      const f = form(mine ? 'Edit your review' : 'Leave a review', [{name: 'stars', label: 'Stars', options: ['5', '4', '3', '2', '1'], value: String(mine ? mine.stars : 5)}, {name: 'text', label: 'Review', type: 'textarea', value: mine ? mine.text : ''}],
        mine ? 'Update review' : 'Save review', async v => { await api('social', 'POST', `/api/v1/reviews/${E(id)}`, {stars: Number(v.stars), text: v.text}); toast('Review saved'); open(id); });
      withEmoji(f, 'text');
      out.replaceChildren(...(rows.length ? rows.map(x => h('div', {class: 'card'}, h('div', {class: 'person'}, avatarEl({name: x.authorName, authorAvatar: x.authorAvatar}, 36),
        h('div', {}, h('b', {}, x.authorName || x.authorId), h('div', {class: 'stars'}, stars(x.stars)))), h('p', {class: 'text'}, x.text || ''),
        x.authorId === store.user.id ? h('span', {class: 'pill'}, 'Your review') : null)) : [empty('No reviews yet.')]),
        id === store.user.id ? h('p', {class: 'muted'}, 'You cannot review yourself.') : f);
    };
    return [form('Whose reviews', [{name: 'id', label: 'User ID'}], 'Open', v => open(v.id.trim())), out];
  }},
  {title: 'Bookmarks', sub: 'Posts you saved.', render: async () => {
    const rows = await api('social', 'GET', '/api/v1/bookmarks?page=0');
    return rows.length ? rows.map(p => postCard(p)) : empty('You have not saved any posts.');
  }},
  {title: 'Suggested people', sub: 'People you may want to follow.', render: async () => {
    const rows = await api('social', 'GET', '/api/v1/people/suggested');
    return rows.length ? rows.map(p => h('div', {class: 'card person'}, avatarEl(p, 44), h('div', {}, h('b', {}, p.name || p.id), h('div', {class: 'muted'}, p.headline || p.id)),
      btn('Follow', async () => { await api('social', 'PUT', `/api/v1/follows/${E(p.id)}`); toast('Following'); }, 'alt'))) : empty('Nobody to suggest yet.');
  }},
  explorerTab('social', ENDPOINTS),
]);
