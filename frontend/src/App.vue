<template>
  <div class="app-shell">
    <header class="app-header">
      <h1>Instakill</h1>
      <nav v-if="user">
        <button @click="activeTab = 'feed'" :class="{ active: activeTab === 'feed' }">Feed</button>
        <button @click="loadAnalytics" :class="{ active: activeTab === 'analytics' }">Analytics</button>
        <span class="user">@{{ user.username }}</span>
        <button @click="logout">Logout</button>
      </nav>
    </header>

    <main class="content">
      <section v-if="!user" class="card">
        <div class="tabs">
          <button :class="{ active: authMode === 'login' }" @click="authMode = 'login'">Login</button>
          <button :class="{ active: authMode === 'register' }" @click="authMode = 'register'">Register</button>
        </div>
        <form @submit.prevent="submitAuth" class="form">
          <input v-model="authForm.usernameOrEmail" v-if="authMode === 'login'" placeholder="Username or email" required>
          <input v-model="authForm.username" v-else placeholder="Username" required minlength="3">
          <input v-model="authForm.email" v-if="authMode === 'register'" type="email" placeholder="Email" required>
          <input v-model="authForm.password" type="password" placeholder="Password" required minlength="6">
          <p v-if="error" class="error">{{ error }}</p>
          <button type="submit">Continue</button>
        </form>
      </section>

      <!-- Wrap Feed in v-if -->
      <section v-if="user && activeTab === 'feed'" class="feed">
        <form @submit.prevent="createNewPost" class="card form composer">
          <textarea v-model="composer.content" rows="3" placeholder="Share something..." required></textarea>

          <div class="funny-row">
            <button
              type="button"
              class="funny-button"
              :disabled="isFunnyfying || !composer.content.trim()"
              :aria-busy="isFunnyfying"
              @click="makeFunnier"
            >
              <span v-if="isFunnyfying" class="spinner" aria-hidden="true"></span>
              {{ isFunnyfying ? 'Making it funnier...' : 'Make It Funnier' }}
            </button>
            <button
              v-if="previousContent !== null && !isFunnyfying"
              type="button"
              class="undo-button"
              @click="undoFunnier"
            >
              Undo
            </button>
            <span v-if="funnyError" class="funny-error" role="status">{{ funnyError }}</span>
          </div>

          <!-- NEW: File Upload Input -->
          <input type="file" @change="handleFileUpload" accept="image/*,video/mp4,video/quicktime" />
          
          <input v-model="composer.imageUrl" placeholder="Or paste an Image/Video URL (optional)">
          <div class="actions">
            <!-- NEW: Dynamic uploading state -->
            <button type="submit" :disabled="isUploading">
              {{ isUploading ? 'Posting...' : 'Post' }}
            </button>
          </div>
        </form>

        <div class="feed-toolbar">
          <h2>Feed</h2>
          <div class="sort">
            <button :class="{ active: sort === 'new' }" @click="changeSort('new')">Newest</button>
            <button :class="{ active: sort === 'trending' }" @click="changeSort('trending')">Trending</button>
          </div>
        </div>

        <article v-for="post in posts" :key="post.id" class="card post">
          <header>
            <div>
              <h3>@{{ post.author.username }}</h3>
              <small>{{ formatDate(post.createdAt) }}</small>
            </div>
            <div class="metrics">
              <span>{{ post.likeCount }} likes</span>
              <span> | </span>
              <span>{{ post.commentCount }} comments</span>
            </div>
          </header>
          <p>{{ post.content }}</p>
          
          <!-- Automatically attempts to render as an image (you could enhance this to use <video> tags if it's an mp4) -->
          <img v-if="post.imageUrl && !post.imageUrl.endsWith('.mp4')" :src="post.imageUrl" alt="post media">
          <video v-else-if="post.imageUrl && post.imageUrl.endsWith('.mp4')" :src="post.imageUrl" controls class="post-video"></video>
          
          <!-- Comments Section -->
          <section class="comments">
            <div v-if="comments[post.id] && comments[post.id].length">
              <div v-for="comment in comments[post.id]" :key="comment.id" class="comment">
                <b>@{{ comment.author.username }}</b> <small>{{ formatDate(comment.createdAt) }}</small>
                <div>{{ comment.content }}</div>
              </div>
            </div>
            <div v-else class="no-comments">
              <em>No comments yet.</em>
            </div>
            <form v-if="user" @submit.prevent="submitComment(post.id)" class="comment-form">
              <input
                v-model="newComment[post.id]"
                :placeholder="'Add a comment...'"
                required
                minlength="1"
              />
              <button type="submit" :disabled="commentLoading[post.id]">Comment</button>
            </form>
            <div v-if="commentError[post.id]" class="error">{{ commentError[post.id] }}</div>
          </section>

          <footer>
            <button @click="togglePostLike(post)">
              {{ post.likedByCurrentUser ? 'Unlike' : 'Like' }}
            </button>
          </footer>
        </article>
      </section>

      <!-- New Analytics Section -->
      <section v-if="user && activeTab === 'analytics'" class="card analytics-view">
        <h2>Your Analytics Dashboard</h2>
        
        <div v-if="analyticsData">
          <div class="stat-box">
             <h3>Performance Rank</h3>
             <p>Your posts rank in the top <strong>{{ analyticsData.topEngagementPercentile.toFixed(1) }}%</strong> of all users by average engagement!</p>
          </div>

          <div class="stat-box">
             <h3>Overall Like-to-Comment Ratio</h3>
             <p>{{ analyticsData.likeToCommentRatio.toFixed(2) }} Likes per Comment</p>
          </div>

          <div class="stat-box">
            <h3>Weekly Activity</h3>
            <ul>
              <li v-for="stat in analyticsData.weeklyStats" :key="stat.week">
                Week {{ stat.week }}: {{ stat.total_posts }} Posts | {{ stat.total_likes }} Likes | {{ stat.total_comments }} Comments
              </li>
            </ul>
          </div>

          <div class="stat-box">
            <h3>Average Likes by Media Type</h3>
            <ul>
               <li v-for="media in analyticsData.avgLikesByMediaType" :key="media.media_type">
                  {{ media.media_type }}: {{ media.avg_likes.toFixed(1) }} likes/post
               </li>
            </ul>
          </div>

          <div class="stat-box">
            <h3>Top 5 Posts by Engagement</h3>
            <ul>
               <li v-for="post in analyticsData.topPosts" :key="post.id">
                 "{{ post.content }}" - <strong>{{ post.engagement }} Engagements</strong>
               </li>
            </ul>
          </div>
        </div>
        <div v-else>Loading analytics...</div>
      </section>
    </main>

    <transition name="toast">
      <div v-if="toastMessage" class="toast" role="status">{{ toastMessage }}</div>
    </transition>
  </div>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import { createPost, fetchMe, listFeed, login, register as registerUser, toggleLike, listComments, addComment, uploadMedia, getAnalytics, funnyfy } from './api'

const user = ref(null)
const posts = ref([])
const sort = ref('new')
const authMode = ref('login')
const error = ref('')
const authForm = reactive({ username: '', email: '', password: '', usernameOrEmail: '' })
const composer = reactive({ content: '', imageUrl: '' })

// Comments state
const comments = reactive({})
const newComment = reactive({})
const commentLoading = reactive({})
const commentError = reactive({})

// NEW: Upload state variables
const selectedFile = ref(null)
const isUploading = ref(false)

// NEW: Analytics variables
const activeTab = ref('feed') // 'feed' or 'analytics'
const analyticsData = ref(null)

// "Make It Funnier" (local LLM) state
const isFunnyfying = ref(false)
const funnyError = ref('')
const previousContent = ref(null) // original text, for undo
const toastMessage = ref('')
let toastTimer = null

onMounted(async () => {
  await bootstrap()
})

async function bootstrap() {
  try {
    user.value = await fetchMe()
    await loadFeed()
  } catch (e) {
    user.value = null
  }
}

async function submitAuth() {
  error.value = ''
  try {
    if (authMode.value === 'login') {
      const result = await login({
        usernameOrEmail: authForm.usernameOrEmail,
        password: authForm.password
      })
      user.value = result.user
    } else {
      const result = await registerUser({
        username: authForm.username,
        email: authForm.email,
        password: authForm.password
      })
      user.value = result.user
    }
    await loadFeed()
  } catch (e) {
    error.value = e.response?.data?.detail || 'Authentication failed'
  }
}

async function loadFeed() {
  posts.value = await listFeed({ sort: sort.value })
  for (const post of posts.value) {
    await loadComments(post.id)
  }
}

async function loadAnalytics() {
  activeTab.value = 'analytics'
  analyticsData.value = await getAnalytics()
}

async function loadComments(postId) {
  try {
    commentError[postId] = ''
    comments[postId] = await listComments(postId)
  } catch (e) {
    comments[postId] = []
    commentError[postId] = 'Failed to load comments'
  }
}

async function submitComment(postId) {
  if (!newComment[postId] || !newComment[postId].trim()) return
  commentLoading[postId] = true
  commentError[postId] = ''
  try {
    await addComment(postId, { content: newComment[postId] })
    newComment[postId] = ''
    await loadComments(postId)
    const post = posts.value.find(p => p.id === postId)
    if (post) post.commentCount = (comments[postId]?.length || 0)
  } catch (e) {
    commentError[postId] = e.response?.data?.detail || 'Failed to add comment'
  } finally {
    commentLoading[postId] = false
  }
}

async function makeFunnier() {
  const text = composer.content.trim()
  if (!text || isFunnyfying.value) return

  isFunnyfying.value = true
  funnyError.value = ''
  try {
    const result = await funnyfy(text)
    previousContent.value = composer.content
    composer.content = result.text
    showToast('Your post just got funnier 😂')
  } catch (e) {
    if (e.code === 'ECONNABORTED') {
      funnyError.value = 'The joke machine took too long. Try again?'
    } else {
      funnyError.value = e.response?.data?.detail || "Couldn't make it funnier right now."
    }
  } finally {
    isFunnyfying.value = false
  }
}

function undoFunnier() {
  if (previousContent.value === null) return
  composer.content = previousContent.value
  previousContent.value = null
}

function showToast(message) {
  toastMessage.value = message
  clearTimeout(toastTimer)
  toastTimer = setTimeout(() => { toastMessage.value = '' }, 3000)
}

// NEW: File handler function
function handleFileUpload(event) {
  selectedFile.value = event.target.files[0]
}

// MODIFIED: Updated post creation logic
async function createNewPost() {
  if (!composer.content.trim()) return

  isUploading.value = true
  let finalImageUrl = composer.imageUrl || null

  try {
    // 1. Upload file if one is selected
    if (selectedFile.value) {
      const uploadResult = await uploadMedia(selectedFile.value)
      finalImageUrl = uploadResult.mediaUrl
    }

    // 2. Create the post
    await createPost({ 
      content: composer.content, 
      imageUrl: finalImageUrl 
    })

    // 3. Clean up the form
    composer.content = ''
    composer.imageUrl = ''
    previousContent.value = null
    funnyError.value = ''
    selectedFile.value = null
    
    // Clear the visual file input
    const fileInput = document.querySelector('input[type="file"]')
    if (fileInput) fileInput.value = ''

    await loadFeed()
  } catch (error) {
    console.error("Error creating post:", error)
    alert("Failed to create post. Check file size or type.")
  } finally {
    isUploading.value = false
  }
}

async function togglePostLike(post) {
  const result = await toggleLike(post.id)
  post.likedByCurrentUser = result.liked
  post.likeCount = result.likeCount
}

function changeSort(next) {
  if (sort.value === next) return
  sort.value = next
  loadFeed()
}

function formatDate(iso) {
  return new Date(iso).toLocaleString()
}

async function logout() {
  try {
    await fetch('/auth/logout', { method: 'POST', credentials: 'include' })
  } catch (e) {
    // ignore
  }
  document.cookie = 'ACCESS_TOKEN=; Max-Age=0; path=/'
  user.value = null
  posts.value = []
}
</script>

<style scoped>
.app-shell {
  max-width: 960px;
  margin: 0 auto;
  padding: 2rem 1rem;
}

.app-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 1.5rem;
}

.app-header nav {
  display: flex;
  align-items: center;
  gap: 1rem;
}

.app-header button {
  background: #111827;
  color: #fff;
  border: none;
  padding: 0.5rem 1rem;
  border-radius: 999px;
  cursor: pointer;
}

.app-header button.active {
  background: #2563eb;
}

.content {
  display: flex;
  flex-direction: column;
  gap: 1.5rem;
}

.card {
  background: #fff;
  border-radius: 16px;
  padding: 1.5rem;
  box-shadow: 0 10px 30px rgba(17, 24, 39, 0.1);
}

.form {
  display: flex;
  flex-direction: column;
  gap: 0.75rem;
}

.form input,
.form textarea {
  width: 100%;
  padding: 0.75rem;
  border-radius: 10px;
  border: 1px solid #d1d5db;
}

.form button {
  align-self: flex-start;
  background: #2563eb;
  color: #fff;
  border: none;
  padding: 0.5rem 1.25rem;
  border-radius: 999px;
}

.tabs {
  display: flex;
  gap: 1rem;
  margin-bottom: 1rem;
}

.tabs button {
  background: transparent;
  border: none;
  font-weight: 600;
  color: #6b7280;
}

.tabs button.active {
  color: #111827;
}

.error {
  color: #ef4444;
}

.feed-toolbar {
  display: flex;
  justify-content: space-between;
  align-items: center;
}

.sort button {
  margin-left: 0.5rem;
  border: none;
  background: #e5e7eb;
  padding: 0.4rem 0.9rem;
  border-radius: 999px;
}

.sort button.active {
  background: #111827;
  color: #fff;
}

.post header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 0.75rem;
}

/* NEW: Added support for styling videos cleanly */
.post img,
.post-video {
  margin-top: 0.75rem;
  width: 100%;
  max-height: 500px;
  object-fit: cover;
  border-radius: 12px;
}

.post footer {
  margin-top: 1rem;
}

.post footer button {
  background: #111827;
  border: none;
  color: #fff;
  padding: 0.4rem 1.2rem;
  border-radius: 999px;
}
.comments {
  margin-top: 1.2rem;
  padding-top: 1rem;
  border-top: 1px solid #e5e7eb;
}
.comment {
  margin-bottom: 0.7rem;
  padding-bottom: 0.5rem;
  border-bottom: 1px solid #f3f4f6;
}
.no-comments {
  color: #6b7280;
  margin-bottom: 0.7rem;
}
.comment-form {
  display: flex;
  gap: 0.5rem;
  margin-top: 0.5rem;
}
.comment-form input {
  flex: 1;
  padding: 0.5rem;
  border-radius: 8px;
  border: 1px solid #d1d5db;
}
.comment-form button {
  background: #2563eb;
  color: #fff;
  border: none;
  padding: 0.4rem 1.1rem;
  border-radius: 999px;
}

/* "Make It Funnier" */
.funny-row {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 0.5rem;
}
.form .funny-button {
  display: inline-flex;
  align-items: center;
  gap: 0.5rem;
  background: #f59e0b;
  color: #111827;
  font-weight: 600;
  cursor: pointer;
}
.form .funny-button:disabled {
  opacity: 0.6;
  cursor: not-allowed;
}
.form .undo-button {
  background: transparent;
  color: #2563eb;
  border: 1px solid #2563eb;
  cursor: pointer;
}
.funny-error {
  color: #b45309;
  font-size: 0.875rem;
}
.spinner {
  width: 14px;
  height: 14px;
  border: 2px solid rgba(17, 24, 39, 0.25);
  border-top-color: #111827;
  border-radius: 50%;
  animation: spin 0.8s linear infinite;
}
@keyframes spin {
  to { transform: rotate(360deg); }
}
.toast {
  position: fixed;
  bottom: 1.5rem;
  right: 1.5rem;
  background: #111827;
  color: #fff;
  padding: 0.75rem 1.25rem;
  border-radius: 12px;
  box-shadow: 0 10px 30px rgba(17, 24, 39, 0.25);
  z-index: 1000;
}
.toast-enter-active,
.toast-leave-active {
  transition: opacity 0.25s, transform 0.25s;
}
.toast-enter-from,
.toast-leave-to {
  opacity: 0;
  transform: translateY(10px);
}

/* NEW Analytics styles */
.analytics-view { padding: 2rem; }
.stat-box { margin-bottom: 1.5rem; padding-bottom: 1rem; border-bottom: 1px solid #e5e7eb; }
.stat-box h3 { margin-bottom: 0.5rem; color: #374151; }
</style>