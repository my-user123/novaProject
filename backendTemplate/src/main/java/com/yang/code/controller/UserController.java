package com.yang.code.controller;

import com.yang.code.common.result.Result;
import com.yang.code.common.utils.SecurityUtils;
import com.yang.code.domain.dto.MyProfileDTO;
import com.yang.code.domain.dto.UserProfileDTO;
import com.yang.code.domain.vo.DraftAndPrivateVO;
import com.yang.code.domain.vo.MyMutualFollowVO;
import com.yang.code.domain.vo.MyProfileVO;
import com.yang.code.domain.vo.UserProfileVO;
import com.yang.code.service.UserBlockService;
import com.yang.code.service.UserFollowService;
import com.yang.code.service.UserService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 用户关系相关接口（关注、拉黑）
 *
 * @author yang
 */
@Slf4j
@RestController
@RequestMapping("/user")
@RequiredArgsConstructor
public class UserController {
    private final UserFollowService userFollowService;
    private final UserBlockService userBlockService;
    private final UserService userService;

    /**
     * 关注用户 需要登录 不在白名单里面
     */
    @PostMapping("/follow/{targetUserId}")
    public Result<Void> follow
    (@PathVariable(required = true, value = "targetUserId") Long targetUserId) {
        Long currentUserId = SecurityUtils.getCurrentUserId();
        if (currentUserId.equals(targetUserId)) {
            return Result.fail("不能关注自己");
        }
        userFollowService.follow(currentUserId, targetUserId);
        return Result.success();
    }

    /**
     * 取消关注用户 需要登录 不在白名单里面
     */
    @PostMapping("/unfollow/{targetUserId}")
    public Result<Void> unfollow(@PathVariable Long targetUserId) {
        Long currentUserId = SecurityUtils.getCurrentUserId();
        if (currentUserId.equals(targetUserId)) {
            return Result.fail("不能取消关注自己");
        }
        userFollowService.unfollow(currentUserId, targetUserId);
        return Result.success();
    }

    /**
     * 拉黑用户 需要登录 不在白名单里面
     */
    @PostMapping("/block/{targetUserId}")
    public Result<Void> block(@PathVariable Long targetUserId) {
        Long currentUserId = SecurityUtils.getCurrentUserId();
        if (currentUserId.equals(targetUserId)) {
            return Result.fail("不能拉黑自己");
        }
        userBlockService.block(currentUserId, targetUserId);
        return Result.success();
    }

    /**
     * 解除拉黑用户 需要登录 不在白名单里面
     */
    @PostMapping("/unblock/{targetUserId}")
    public Result<Void> unblock(@PathVariable Long targetUserId) {
        Long currentUserId = SecurityUtils.getCurrentUserId();
        if (currentUserId.equals(targetUserId)) {
            return Result.fail("不能拉黑自己");
        }
        userBlockService.unblock(currentUserId, targetUserId);
        return Result.success();
    }

    /**
     * 查询与某人的关系状态（是否关注了、是否拉黑了） 需要登陆 不在白名单
     */
    @GetMapping("/relation/{targetUserId}")
    public Result<Map<String, Boolean>> relation(@PathVariable Long targetUserId) {
        Long currentUserId = SecurityUtils.getCurrentUserId();
        if (currentUserId.equals(targetUserId)) {
            return Result.fail("不能查询自己和自己的关系");
        }
        Map<String, Boolean> map = new HashMap<>();
        boolean blocked = userBlockService.checkIsBlocked(currentUserId, targetUserId);
        map.put("isBlocked", blocked);
        if (blocked) {
            map.put("isFollowing", false);
        } else {
            boolean following = userFollowService.checkIsFollowed(currentUserId, targetUserId);
            map.put("isFollowing", following);
        }
        return Result.success(map);
    }

    /**
     * 查看他人主页 可以不登陆，也可以登录
     * POST /user/profile body: { targetUserId, pageNum, pageSize }
     */
    @PostMapping("/profile")
    public Result<UserProfileVO> profile(@Valid @RequestBody UserProfileDTO userProfileDTO) {
        UserProfileVO userProfileVO = userService.profile(userProfileDTO);
        return Result.success(userProfileVO);
    }

    /**
     * 用户查看自己的主页 (必须登录) 不在白名单里面
     * 不需要前端传递任何的参数吗？？ 不是的 因为作品那一块儿的话 肯定还是分页查询
     */
    @GetMapping("/profile/me")
    public Result<MyProfileVO> myProfile(@Valid MyProfileDTO myProfileDTO) {
        MyProfileVO vo = userService.myProfile(myProfileDTO);
        return Result.success(vo);
    }

    /**
     * 我的草稿箱（需登录）
     */
    @GetMapping("/my/drafts")
    public Result<?> myDrafts(@Valid MyProfileDTO myProfileDTO) {
        DraftAndPrivateVO draftAndPrivateVO = userService.myDrafts(myProfileDTO);
        return Result.success(draftAndPrivateVO);
    }

    /**
     * 我的私密作品（需登录）
     */
    @GetMapping("/my/private")
    public Result<?> myPrivate(@Valid MyProfileDTO myProfileDTO) {
        DraftAndPrivateVO draftAndPrivateVO = userService.myPrivates(myProfileDTO);
        return Result.success(draftAndPrivateVO);
    }


    /**
     * 查询与当前登录用户互相关注的人（需登录）。
     *
     * @return 互关用户列表
     */
    @GetMapping("/mutual/list")
    public Result<List<MyMutualFollowVO>> myMutualFollow() {
        List<MyMutualFollowVO> myMutualFollowers = userFollowService.findMyMutualFollowers();
        return Result.success(myMutualFollowers);
    }
}
