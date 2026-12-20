#if defined(__ANDROID__)

#include <vulkan/vulkan.h>

namespace {
PFN_vkEnumerateInstanceVersion pfnEnumerateInstanceVersion = NULL;
PFN_vkGetPhysicalDeviceFeatures2 pfnGetPhysicalDeviceFeatures2 = NULL;
PFN_vkGetPhysicalDeviceProperties2 pfnGetPhysicalDeviceProperties2 = NULL;
PFN_vkGetPhysicalDeviceSurfaceCapabilities2KHR pfnGetPhysicalDeviceSurfaceCapabilities2KHR = NULL;
PFN_vkCmdBeginRendering pfnCmdBeginRendering = NULL;
PFN_vkCmdEndRendering pfnCmdEndRendering = NULL;
PFN_vkCmdSetCullMode pfnCmdSetCullMode = NULL;
PFN_vkCmdSetFrontFace pfnCmdSetFrontFace = NULL;
PFN_vkCmdSetDepthTestEnable pfnCmdSetDepthTestEnable = NULL;
PFN_vkCmdSetDepthWriteEnable pfnCmdSetDepthWriteEnable = NULL;
PFN_vkCmdSetDepthCompareOp pfnCmdSetDepthCompareOp = NULL;
PFN_vkCmdSetDepthBiasEnable pfnCmdSetDepthBiasEnable = NULL;
PFN_vkCmdSetStencilTestEnable pfnCmdSetStencilTestEnable = NULL;
PFN_vkCmdSetStencilOp pfnCmdSetStencilOp = NULL;

template <typename T>
T LoadInstanceFn(VkInstance instance, const char *name, const char *fallback) {
    PFN_vkVoidFunction fn = vkGetInstanceProcAddr(instance, name);
    if (!fn && fallback) {
        fn = vkGetInstanceProcAddr(instance, fallback);
    }
    return reinterpret_cast<T>(fn);
}

template <typename T>
T LoadDeviceFn(VkDevice device, const char *name, const char *fallback) {
    PFN_vkVoidFunction fn = vkGetDeviceProcAddr(device, name);
    if (!fn && fallback) {
        fn = vkGetDeviceProcAddr(device, fallback);
    }
    return reinterpret_cast<T>(fn);
}
}

extern "C" {

void gtasa_vk_android_set_instance(VkInstance instance) {
    pfnGetPhysicalDeviceFeatures2 = LoadInstanceFn<PFN_vkGetPhysicalDeviceFeatures2>(
        instance, "vkGetPhysicalDeviceFeatures2", "vkGetPhysicalDeviceFeatures2KHR");
    pfnGetPhysicalDeviceProperties2 = LoadInstanceFn<PFN_vkGetPhysicalDeviceProperties2>(
        instance, "vkGetPhysicalDeviceProperties2", "vkGetPhysicalDeviceProperties2KHR");
    pfnGetPhysicalDeviceSurfaceCapabilities2KHR =
        LoadInstanceFn<PFN_vkGetPhysicalDeviceSurfaceCapabilities2KHR>(
            instance, "vkGetPhysicalDeviceSurfaceCapabilities2KHR", NULL);
}

void gtasa_vk_android_set_device(VkDevice device) {
    pfnCmdBeginRendering = LoadDeviceFn<PFN_vkCmdBeginRendering>(
        device, "vkCmdBeginRendering", "vkCmdBeginRenderingKHR");
    pfnCmdEndRendering = LoadDeviceFn<PFN_vkCmdEndRendering>(
        device, "vkCmdEndRendering", "vkCmdEndRenderingKHR");
    pfnCmdSetCullMode = LoadDeviceFn<PFN_vkCmdSetCullMode>(
        device, "vkCmdSetCullMode", "vkCmdSetCullModeEXT");
    pfnCmdSetFrontFace = LoadDeviceFn<PFN_vkCmdSetFrontFace>(
        device, "vkCmdSetFrontFace", "vkCmdSetFrontFaceEXT");
    pfnCmdSetDepthTestEnable = LoadDeviceFn<PFN_vkCmdSetDepthTestEnable>(
        device, "vkCmdSetDepthTestEnable", "vkCmdSetDepthTestEnableEXT");
    pfnCmdSetDepthWriteEnable = LoadDeviceFn<PFN_vkCmdSetDepthWriteEnable>(
        device, "vkCmdSetDepthWriteEnable", "vkCmdSetDepthWriteEnableEXT");
    pfnCmdSetDepthCompareOp = LoadDeviceFn<PFN_vkCmdSetDepthCompareOp>(
        device, "vkCmdSetDepthCompareOp", "vkCmdSetDepthCompareOpEXT");
    pfnCmdSetDepthBiasEnable = LoadDeviceFn<PFN_vkCmdSetDepthBiasEnable>(
        device, "vkCmdSetDepthBiasEnable", "vkCmdSetDepthBiasEnableEXT");
    pfnCmdSetStencilTestEnable = LoadDeviceFn<PFN_vkCmdSetStencilTestEnable>(
        device, "vkCmdSetStencilTestEnable", "vkCmdSetStencilTestEnableEXT");
    pfnCmdSetStencilOp = LoadDeviceFn<PFN_vkCmdSetStencilOp>(
        device, "vkCmdSetStencilOp", "vkCmdSetStencilOpEXT");
}

VKAPI_ATTR VkResult VKAPI_CALL vkEnumerateInstanceVersion(uint32_t *pApiVersion) {
    if (!pfnEnumerateInstanceVersion) {
        pfnEnumerateInstanceVersion = reinterpret_cast<PFN_vkEnumerateInstanceVersion>(
            vkGetInstanceProcAddr(VK_NULL_HANDLE, "vkEnumerateInstanceVersion"));
    }
    if (pfnEnumerateInstanceVersion) {
        return pfnEnumerateInstanceVersion(pApiVersion);
    }
    if (pApiVersion) {
        *pApiVersion = VK_API_VERSION_1_0;
    }
    return VK_SUCCESS;
}

VKAPI_ATTR void VKAPI_CALL vkGetPhysicalDeviceFeatures2(
    VkPhysicalDevice physicalDevice, VkPhysicalDeviceFeatures2 *pFeatures) {
    if (pfnGetPhysicalDeviceFeatures2) {
        pfnGetPhysicalDeviceFeatures2(physicalDevice, pFeatures);
    } else if (pFeatures) {
        vkGetPhysicalDeviceFeatures(physicalDevice, &pFeatures->features);
    }
}

VKAPI_ATTR void VKAPI_CALL vkGetPhysicalDeviceProperties2(
    VkPhysicalDevice physicalDevice, VkPhysicalDeviceProperties2 *pProperties) {
    if (pfnGetPhysicalDeviceProperties2) {
        pfnGetPhysicalDeviceProperties2(physicalDevice, pProperties);
    } else if (pProperties) {
        vkGetPhysicalDeviceProperties(physicalDevice, &pProperties->properties);
    }
}

VKAPI_ATTR VkResult VKAPI_CALL vkGetPhysicalDeviceSurfaceCapabilities2KHR(
    VkPhysicalDevice physicalDevice,
    const VkPhysicalDeviceSurfaceInfo2KHR *pSurfaceInfo,
    VkSurfaceCapabilities2KHR *pSurfaceCapabilities) {
    if (pfnGetPhysicalDeviceSurfaceCapabilities2KHR) {
        return pfnGetPhysicalDeviceSurfaceCapabilities2KHR(
            physicalDevice, pSurfaceInfo, pSurfaceCapabilities);
    }
    return VK_ERROR_EXTENSION_NOT_PRESENT;
}

VKAPI_ATTR void VKAPI_CALL vkCmdBeginRendering(
    VkCommandBuffer commandBuffer, const VkRenderingInfo *pRenderingInfo) {
    if (pfnCmdBeginRendering) {
        pfnCmdBeginRendering(commandBuffer, pRenderingInfo);
    }
}

VKAPI_ATTR void VKAPI_CALL vkCmdEndRendering(VkCommandBuffer commandBuffer) {
    if (pfnCmdEndRendering) {
        pfnCmdEndRendering(commandBuffer);
    }
}

VKAPI_ATTR void VKAPI_CALL vkCmdSetCullMode(
    VkCommandBuffer commandBuffer, VkCullModeFlags cullMode) {
    if (pfnCmdSetCullMode) {
        pfnCmdSetCullMode(commandBuffer, cullMode);
    }
}

VKAPI_ATTR void VKAPI_CALL vkCmdSetFrontFace(
    VkCommandBuffer commandBuffer, VkFrontFace frontFace) {
    if (pfnCmdSetFrontFace) {
        pfnCmdSetFrontFace(commandBuffer, frontFace);
    }
}

VKAPI_ATTR void VKAPI_CALL vkCmdSetDepthTestEnable(
    VkCommandBuffer commandBuffer, VkBool32 depthTestEnable) {
    if (pfnCmdSetDepthTestEnable) {
        pfnCmdSetDepthTestEnable(commandBuffer, depthTestEnable);
    }
}

VKAPI_ATTR void VKAPI_CALL vkCmdSetDepthWriteEnable(
    VkCommandBuffer commandBuffer, VkBool32 depthWriteEnable) {
    if (pfnCmdSetDepthWriteEnable) {
        pfnCmdSetDepthWriteEnable(commandBuffer, depthWriteEnable);
    }
}

VKAPI_ATTR void VKAPI_CALL vkCmdSetDepthCompareOp(
    VkCommandBuffer commandBuffer, VkCompareOp depthCompareOp) {
    if (pfnCmdSetDepthCompareOp) {
        pfnCmdSetDepthCompareOp(commandBuffer, depthCompareOp);
    }
}

VKAPI_ATTR void VKAPI_CALL vkCmdSetDepthBiasEnable(
    VkCommandBuffer commandBuffer, VkBool32 depthBiasEnable) {
    if (pfnCmdSetDepthBiasEnable) {
        pfnCmdSetDepthBiasEnable(commandBuffer, depthBiasEnable);
    }
}

VKAPI_ATTR void VKAPI_CALL vkCmdSetStencilTestEnable(
    VkCommandBuffer commandBuffer, VkBool32 stencilTestEnable) {
    if (pfnCmdSetStencilTestEnable) {
        pfnCmdSetStencilTestEnable(commandBuffer, stencilTestEnable);
    }
}

VKAPI_ATTR void VKAPI_CALL vkCmdSetStencilOp(
    VkCommandBuffer commandBuffer, VkStencilFaceFlags faceMask,
    VkStencilOp failOp, VkStencilOp passOp, VkStencilOp depthFailOp, VkCompareOp compareOp) {
    if (pfnCmdSetStencilOp) {
        pfnCmdSetStencilOp(commandBuffer, faceMask, failOp, passOp, depthFailOp, compareOp);
    }
}

}

#endif
