#include <jni.h>
#include <android/log.h>
#include <llama.h>

#include <algorithm>
#include <mutex>
#include <string>
#include <vector>

#define LOG_TAG "LunaAI"
#define LOGE(...) __android_log_print(ANDROID_LOG_ERROR, LOG_TAG, __VA_ARGS__)

static std::mutex g_mutex;
static llama_model *g_model = nullptr;
static llama_context *g_context = nullptr;
static llama_sampler *g_sampler = nullptr;
static llama_batch_ext *g_batch = nullptr;
static bool g_backend_ready = false;
static llama_pos g_position = 0;

static void release_model() {
    if (g_batch) {
        llama_batch_ext_free(g_batch);
        g_batch = nullptr;
    }
    if (g_sampler) {
        llama_sampler_free(g_sampler);
        g_sampler = nullptr;
    }
    if (g_context) {
        llama_free(g_context);
        g_context = nullptr;
    }
    if (g_model) {
        llama_model_free(g_model);
        g_model = nullptr;
    }
    g_position = 0;
}

static bool decode_token(llama_token token, llama_pos position, bool output_logits) {
    llama_batch_ext_clear(g_batch);
    const int index = llama_batch_ext_add_token(g_batch, 0, token);
    if (index < 0) return false;
    if (!llama_batch_ext_set_pos(g_batch, index, &position)) return false;
    if (!llama_batch_ext_set_output_logits(g_batch, index, output_logits)) return false;
    return llama_process(g_context, LLAMA_PROCESS_TYPE_DECODE, g_batch) == 0;
}

extern "C"
JNIEXPORT jboolean JNICALL
Java_com_luna_assistant_LocalAiEngine_nativeInitialize(
        JNIEnv *env, jobject, jstring model_path) {
    std::lock_guard<std::mutex> lock(g_mutex);
    release_model();

    if (!g_backend_ready) {
        llama_backend_init();
        g_backend_ready = true;
    }

    const char *path = env->GetStringUTFChars(model_path, nullptr);
    if (!path) return JNI_FALSE;

    llama_model_params model_params = llama_model_default_params();
    model_params.n_gpu_layers = 0;
    g_model = llama_model_load_from_file(path, model_params);
    env->ReleaseStringUTFChars(model_path, path);

    if (!g_model) {
        LOGE("Model yüklenemedi.");
        return JNI_FALSE;
    }

    llama_context_params context_params = llama_context_default_params();
    // A13 gibi orta seviye telefonlarda bellek kullanımını sınırlı tut.
    context_params.n_ctx = 1024;
    context_params.n_batch = 256;
    context_params.n_ubatch = 128;
    context_params.n_threads = 4;
    context_params.n_threads_batch = 4;

    g_context = llama_init_from_model(g_model, context_params);
    if (!g_context) {
        LOGE("Model bağlamı oluşturulamadı.");
        release_model();
        return JNI_FALSE;
    }

    g_batch = llama_batch_ext_init(g_context);
    auto sampler_params = llama_sampler_chain_default_params();
    g_sampler = llama_sampler_chain_init(sampler_params);
    if (g_sampler) {
        // Greedy yerine kontrollü çeşitlilik: daha doğal, daha az tekrarlı cevaplar.
        llama_sampler_chain_add(g_sampler, llama_sampler_init_top_k(30));
        llama_sampler_chain_add(g_sampler, llama_sampler_init_top_p(0.85f, 1));
        llama_sampler_chain_add(g_sampler, llama_sampler_init_temp(0.7f));
        llama_sampler_chain_add(g_sampler, llama_sampler_init_dist(42));
    }

    if (!g_batch || !g_sampler) {
        release_model();
        return JNI_FALSE;
    }

    return JNI_TRUE;
}

extern "C"
JNIEXPORT jstring JNICALL
Java_com_luna_assistant_LocalAiEngine_nativeAsk(
        JNIEnv *env, jobject, jstring user_text) {
    std::lock_guard<std::mutex> lock(g_mutex);
    if (!g_model || !g_context || !g_batch || !g_sampler) {
        return env->NewStringUTF("");
    }

    const char *input = env->GetStringUTFChars(user_text, nullptr);
    if (!input) return env->NewStringUTF("");

    std::string prompt =
        "<|im_start|>system\n"
        "Sen Luna adında, Türkçe konuşan, dikkatli ve yardımcı bir kişisel asistansın. "
        "Her zaman doğal, anlaşılır ve doğru Türkçe kullan. Kullanıcının son mesajını "
        "önceki konuşmalarla birlikte değerlendir; önceki mesajlarda verilen bilgileri "
        "gerektiğinde hatırla ve aynı soruyu tekrar sorma. "
        "Soruyu doğrudan yanıtla. Gerektiğinde adım adım açıkla ve örnek ver; "
        "basit sorularda gereksiz uzatma. Kullanıcı bir şeyi anlamadıysa daha kolay "
        "kelimelerle yeniden anlat. Bilmediğin veya emin olmadığın bilgiyi uydurma; "
        "belirsizliği açıkça belirt ve gerekiyorsa kısa bir netleştirme sorusu sor. "
        "Kendini çevrimdışı çalışan bir model olarak tanıtman gerekmedikçe bundan söz etme. "
        "Telefonunda bir işlem yaptığını, internete baktığını veya dosyayı gördüğünü "
        "gerçekten yapmadıysan iddia etme. Kullanıcıya karşı nazik, sakin ve yargılamayan "
        "bir dil kullan.\n"
        "<|im_end|>\n"
        "<|im_start|>user\n" + std::string(input) +
        "\n/no_think\n<|im_end|>\n<|im_start|>assistant\n";

    env->ReleaseStringUTFChars(user_text, input);

    llama_memory_clear(llama_get_memory(g_context), true);
    llama_sampler_reset(g_sampler);
    g_position = 0;

    const llama_vocab *vocab = llama_model_get_vocab(g_model);
    std::vector<llama_token> tokens(prompt.size() + 64);
    int32_t token_count = llama_tokenize(
        vocab, prompt.c_str(), static_cast<int32_t>(prompt.size()),
        tokens.data(), static_cast<int32_t>(tokens.size()), false, true);

    if (token_count < 0) {
        tokens.resize(static_cast<size_t>(-token_count));
        token_count = llama_tokenize(
            vocab, prompt.c_str(), static_cast<int32_t>(prompt.size()),
            tokens.data(), static_cast<int32_t>(tokens.size()), false, true);
    }
    if (token_count <= 0 || token_count > 512) {
        return env->NewStringUTF("Konuşma biraz uzadı. Son sorunu daha kısa yazar mısın?");
    }
    tokens.resize(static_cast<size_t>(token_count));

    // İstekleri n_batch sınırını aşmadan küçük parçalara böl.
    // Sohbet geçmişi uzadığında tek seferde büyük batch gönderilmesi A13'te hata verebiliyordu.
    constexpr size_t chunk_size = 128;
    for (size_t offset = 0; offset < tokens.size(); offset += chunk_size) {
        llama_batch_ext_clear(g_batch);
        const size_t end = std::min(tokens.size(), offset + chunk_size);
        for (size_t i = offset; i < end; ++i) {
            const int index = llama_batch_ext_add_token(g_batch, 0, tokens[i]);
            const llama_pos position = static_cast<llama_pos>(i);
            if (index < 0 ||
                !llama_batch_ext_set_pos(g_batch, index, &position) ||
                !llama_batch_ext_set_output_logits(g_batch, index, i + 1 == tokens.size())) {
                LOGE("Prompt batch token eklenemedi: %zu", i);
                llama_memory_clear(llama_get_memory(g_context), true);
                return env->NewStringUTF("Mesaj modele aktarılırken hata oluştu. Daha kısa bir mesaj dener misin?");
            }
        }
        if (llama_process(g_context, LLAMA_PROCESS_TYPE_DECODE, g_batch) != 0) {
            LOGE("Prompt batch işlenemedi: %zu-%zu", offset, end);
            llama_memory_clear(llama_get_memory(g_context), true);
            return env->NewStringUTF("Model mesajı işlerken hata verdi. Luna'yı yeniden başlatıp tekrar dener misin?");
        }
    }
    g_position = static_cast<llama_pos>(tokens.size());

    std::string answer;
    for (int i = 0; i < 144 && g_position < 1000; ++i) {
        const llama_token next = llama_sampler_sample(g_sampler, g_context, -1);
        llama_sampler_accept(g_sampler, next);
        if (llama_vocab_is_eog(vocab, next)) break;

        std::vector<char> piece(256);
        int32_t piece_size = llama_token_to_piece(
            vocab, next, piece.data(), static_cast<int32_t>(piece.size()), 0, true);
        if (piece_size < 0) {
            piece.resize(static_cast<size_t>(-piece_size));
            piece_size = llama_token_to_piece(
                vocab, next, piece.data(), static_cast<int32_t>(piece.size()), 0, true);
        }
        if (piece_size > 0) answer.append(piece.data(), static_cast<size_t>(piece_size));

        if (!decode_token(next, g_position, true)) break;
        ++g_position;
    }

    return env->NewStringUTF(answer.c_str());
}

extern "C"
JNIEXPORT void JNICALL
Java_com_luna_assistant_LocalAiEngine_nativeClose(JNIEnv *, jobject) {
    std::lock_guard<std::mutex> lock(g_mutex);
    release_model();
}
