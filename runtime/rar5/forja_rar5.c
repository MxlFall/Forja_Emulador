/* Small JNI read-only adapter for libarchive RAR5. Never creates filesystem
 * objects. Java owns validation, staging, size limits and all output writes. */
#include <jni.h>
#include <archive.h>
#include <archive_entry.h>
#include <stdint.h>
#include <stdlib.h>
#include <string.h>

struct reader {struct archive *a; struct archive_entry *entry;};
static struct reader *reader(jlong h){return (struct reader *)(intptr_t)h;}
static void fail(JNIEnv *env,const char *message){
    jclass ex=(*env)->FindClass(env,"java/io/IOException");
    if(ex)(*env)->ThrowNew(env,ex,message);
}
static void dispose(struct reader *r){if(r){if(r->a)archive_read_free(r->a);free(r);}}
#define JNI_NAME(x) Java_com_mxlfall_forjaemulador_ForjaRar5Import_00024Native_##x

JNIEXPORT jlong JNICALL JNI_NAME(open)(JNIEnv *env,jclass cls,jbyteArray path){
    (void)cls;
    if(!path){fail(env,"Caminho RAR5 invalido.");return 0;}
    jsize len=(*env)->GetArrayLength(env,path);
    if(len<=0||len>16384){fail(env,"Caminho RAR5 invalido.");return 0;}
    char *p=malloc((size_t)len+1);
    if(!p){fail(env,"Memoria insuficiente.");return 0;}
    (*env)->GetByteArrayRegion(env,path,0,len,(jbyte*)p);
    if((*env)->ExceptionCheck(env)){free(p);return 0;}
    if(memchr(p,0,(size_t)len)){free(p);fail(env,"Caminho RAR5 invalido.");return 0;}
    p[len]=0;
    struct reader *r=calloc(1,sizeof(*r));
    if(!r){free(p);fail(env,"Memoria insuficiente.");return 0;}
    r->a=archive_read_new();
    if(!r->a||archive_read_support_filter_none(r->a)!=ARCHIVE_OK||
       archive_read_support_format_rar5(r->a)!=ARCHIVE_OK||
       archive_read_open_filename(r->a,p,65536)!=ARCHIVE_OK){
        free(p);dispose(r);fail(env,"Nao foi possivel abrir RAR5.");return 0;
    }
    free(p);
    return (jlong)(intptr_t)r;
}
JNIEXPORT jbyteArray JNICALL JNI_NAME(next)(JNIEnv *env,jclass cls,jlong handle){
    (void)cls;struct reader *r=reader(handle);
    if(!r){fail(env,"Leitor fechado.");return NULL;}
    int status=archive_read_next_header(r->a,&r->entry);
    if(status==ARCHIVE_EOF)return NULL;
    if(status!=ARCHIVE_OK||!r->entry){fail(env,"Cabecalho RAR5 invalido, incompleto ou criptografado.");return NULL;}
    if(archive_entry_is_encrypted(r->entry)||archive_entry_hardlink(r->entry)||archive_entry_symlink(r->entry)){
        fail(env,"RAR5 protegido ou com links nao suportado.");return NULL;
    }
    int type=archive_entry_filetype(r->entry);
    if(type!=AE_IFREG&&type!=AE_IFDIR){fail(env,"Tipo especial RAR5 nao permitido.");return NULL;}
    if(!archive_entry_size_is_set(r->entry)||archive_entry_size(r->entry)<0||
       (type==AE_IFDIR&&archive_entry_size(r->entry)!=0)){
        fail(env,"Tamanho RAR5 invalido.");return NULL;
    }
    const char *name=archive_entry_pathname_utf8(r->entry);
    if(!name){fail(env,"Nome RAR5 nao codificado em UTF-8.");return NULL;}
    size_t len=strlen(name);
    if(len==0||len>4096){fail(env,"Nome RAR5 invalido.");return NULL;}
    jbyteArray result=(*env)->NewByteArray(env,(jsize)len);
    if(result)(*env)->SetByteArrayRegion(env,result,0,(jsize)len,(const jbyte*)name);
    return result;
}
JNIEXPORT jlong JNICALL JNI_NAME(size)(JNIEnv *env,jclass cls,jlong handle){
    (void)cls;struct reader *r=reader(handle);
    if(!r||!r->entry){fail(env,"Entrada indisponivel.");return -2;}
    return archive_entry_filetype(r->entry)==AE_IFDIR?-1:(jlong)archive_entry_size(r->entry);
}
JNIEXPORT jint JNICALL JNI_NAME(read)(JNIEnv *env,jclass cls,jlong handle,jbyteArray data){
    (void)cls;struct reader *r=reader(handle);
    if(!r||!r->entry||!data){fail(env,"Entrada indisponivel.");return -1;}
    unsigned char buffer[65536];
    jsize capacity=(*env)->GetArrayLength(env,data);
    if(capacity<=0){fail(env,"Buffer invalido.");return -1;}
    size_t len=(size_t)capacity<sizeof(buffer)?(size_t)capacity:sizeof(buffer);
    la_ssize_t n=archive_read_data(r->a,buffer,len);
    if(n<0||n>(la_ssize_t)len){fail(env,"Dados RAR5 invalidos, incompletos ou criptografados.");return -1;}
    if(n>0)(*env)->SetByteArrayRegion(env,data,0,(jsize)n,(const jbyte*)buffer);
    return (jint)n;
}
JNIEXPORT void JNICALL JNI_NAME(close)(JNIEnv *env,jclass cls,jlong handle){
    (void)env;(void)cls;dispose(reader(handle));
}
